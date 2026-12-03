package com.tacztycoon.entity.enemy;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.compat.TaczCompat;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.function.Supplier;

/**
 * Lets mobs use TaCZ guns through TaCZ's own shooter API (IGunOperator, mixed into every LivingEntity), so bullets,
 * damage, sounds and muzzle flashes are TaCZ's. Everything goes through reflection: TaCZ is not a compile dependency.
 */
public final class EnemyGuns {
    private static Method fromLiving;
    private static Method initialData;
    private static Method draw;
    private static Method aim;
    private static Method bolt;
    private static Method shoot;
    private static boolean resolved;
    private static boolean usable;

    private EnemyGuns() {
    }

    private static synchronized void resolve() {
        if (resolved) {
            return;
        }
        resolved = true;
        try {
            Class<?> op = Class.forName("com.tacz.guns.api.entity.IGunOperator");
            fromLiving = op.getMethod("fromLivingEntity", LivingEntity.class);
            initialData = op.getMethod("initialData");
            draw = op.getMethod("draw", Supplier.class);
            aim = op.getMethod("aim", boolean.class);
            bolt = op.getMethod("bolt");
            shoot = op.getMethod("shoot", Supplier.class, Supplier.class);
            usable = true;
        } catch (ReflectiveOperationException | LinkageError e) {
            TaczTycoon.LOGGER.warn("TaCZ shooter API not found, armed enemies will fight hand to hand: {}", e.toString());
        }
    }

    public static boolean usable() {
        resolve();
        return usable && TaczCompat.available();
    }

    @Nullable
    private static Object operator(LivingEntity mob) {
        try {
            return fromLiving.invoke(null, mob);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return null;
        }
    }

    /** Resets TaCZ's shooter state and draws whatever is in the main hand. */
    public static boolean ready(LivingEntity mob) {
        if (!usable()) {
            return false;
        }
        Object op = operator(mob);
        if (op == null) {
            return false;
        }
        try {
            initialData.invoke(op);
            Supplier<ItemStack> hand = mob::getMainHandItem;
            draw.invoke(op, hand);
            return true;
        } catch (ReflectiveOperationException | RuntimeException e) {
            TaczTycoon.LOGGER.debug("TaCZ draw failed for {}: {}", mob, e.toString());
            return false;
        }
    }

    public static void aim(LivingEntity mob, boolean aiming) {
        Object op = usable() ? operator(mob) : null;
        if (op != null) {
            try {
                aim.invoke(op, aiming);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // cosmetic
            }
        }
    }

    public static void bolt(LivingEntity mob) {
        Object op = usable() ? operator(mob) : null;
        if (op != null) {
            try {
                bolt.invoke(op);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // the next shot asks again
            }
        }
    }

    /** Fires once; returns TaCZ's ShootResult name (SUCCESS, COOL_DOWN, NO_AMMO, NEED_BOLT, NOT_DRAW, ...) or "ERROR". */
    public static String shoot(LivingEntity mob, float pitch, float yaw) {
        Object op = usable() ? operator(mob) : null;
        if (op == null) {
            return "ERROR";
        }
        try {
            Supplier<Float> p = () -> pitch;
            Supplier<Float> y = () -> yaw;
            Object result = shoot.invoke(op, p, y);
            return result instanceof Enum<?> e ? e.name() : String.valueOf(result);
        } catch (ReflectiveOperationException | RuntimeException e) {
            return "ERROR";
        }
    }

    // ------------------------------------------------------------------------------------------------ gun items
    /** Picks an installed gun from the list (or any installed gun that is not a launcher). */
    @Nullable
    public static ResourceLocation pick(List<String> wanted, RandomSource random) {
        List<ResourceLocation> ok = new ArrayList<>();
        for (String s : wanted) {
            ResourceLocation id = ResourceLocation.tryParse(s);
            if (id != null && TaczCompat.gunExists(id)) {
                ok.add(id);
            }
        }
        if (ok.isEmpty()) {
            Collection<ResourceLocation> all = TaczCompat.gunIds();
            for (ResourceLocation id : all) {
                String p = id.getPath();
                if (!p.contains("rpg") && !p.contains("m320") && !p.contains("mortar") && !p.contains("worldbreaker")
                        && !p.contains("thumper")) {
                    ok.add(id);
                }
            }
        }
        return ok.isEmpty() ? null : ok.get(random.nextInt(ok.size()));
    }

    /** A loaded TaCZ gun stack (full magazine, round chambered, automatic fire when the gun has it). */
    public static ItemStack gunStack(ResourceLocation gunId) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "modern_kinetic_gun"));
        if (item == null || item == net.minecraft.world.item.Items.AIR) {
            return ItemStack.EMPTY;
        }
        ItemStack stack = new ItemStack(item);
        CompoundTag tag = stack.getOrCreateTag();
        tag.putString("GunId", gunId.toString());
        tag.putString("GunFireMode", fireMode(gunId));
        refill(stack);
        return stack;
    }

    public static boolean isGun(ItemStack stack) {
        return !stack.isEmpty() && stack.hasTag() && stack.getTag().contains("GunId");
    }

    public static int magazine(ItemStack stack) {
        ResourceLocation id = TaczCompat.gunId(stack);
        Object data = id == null ? null : TaczCompat.gunData(id);
        if (data != null) {
            try {
                Object n = data.getClass().getMethod("getAmmoAmount").invoke(data);
                if (n instanceof Integer i && i > 0) {
                    return i;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // default below
            }
        }
        return 30;
    }

    /** Reloads by hand (mobs carry no ammo items; TaCZ's own reload would look for them in an inventory). */
    public static void refill(ItemStack stack) {
        CompoundTag tag = stack.getOrCreateTag();
        tag.putInt("GunCurrentAmmoCount", magazine(stack));
        tag.putBoolean("HasBulletInBarrel", true);
    }

    private static String fireMode(ResourceLocation gunId) {
        Object data = TaczCompat.gunData(gunId);
        if (data != null) {
            try {
                Object modes = data.getClass().getMethod("getFireModeSet").invoke(data);
                if (modes instanceof Collection<?> c && !c.isEmpty()) {
                    String first = null;
                    for (Object m : c) {
                        String name = m instanceof Enum<?> e ? e.name() : String.valueOf(m);
                        if ("AUTO".equals(name)) {
                            return name;
                        }
                        if (first == null) {
                            first = name;
                        }
                    }
                    return first;
                }
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                // default below
            }
        }
        return "SEMI";
    }
}
