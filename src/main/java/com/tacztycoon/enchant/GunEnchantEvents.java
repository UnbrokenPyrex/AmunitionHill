package com.tacztycoon.enchant;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Money;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraftforge.common.Tags;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.WeakHashMap;

/** Applies gun enchantments when a TaCZ bullet hits or kills, and lets anvils put gun enchantment books on guns. */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class GunEnchantEvents {
    private static final ResourceLocation BULLET = new ResourceLocation("tacz", "bullet");
    /** TaCZ hurts twice per hit (armour-piercing part + the rest); proc-style effects run once per target per tick. */
    private static final Map<Entity, Long> LAST_PROC = new WeakHashMap<>();

    private GunEnchantEvents() {
    }

    private static boolean isBullet(DamageSource source) {
        Entity direct = source.getDirectEntity();
        if (direct != null && BULLET.equals(ForgeRegistries.ENTITY_TYPES.getKey(direct.getType()))) {
            return true;
        }
        return source.typeHolder().unwrapKey().map(k -> "tacz".equals(k.location().getNamespace())).orElse(false);
    }

    /** The gun that fired, if the damage is a TaCZ bullet from a living shooter holding a gun. */
    @Nullable
    private static ItemStack firedGun(DamageSource source) {
        if (!isBullet(source) || !(source.getEntity() instanceof LivingEntity shooter)) {
            return null;
        }
        ItemStack gun = shooter.getMainHandItem();
        return TaczCompat.isGun(gun) && gun.isEnchanted() ? gun : null;
    }

    private static int level(ItemStack gun, Enchantment ench) {
        return gun.getEnchantmentLevel(ench);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onHurt(LivingHurtEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) {
            return;
        }
        ItemStack gun = firedGun(event.getSource());
        if (gun == null) {
            return;
        }
        LivingEntity shooter = (LivingEntity) event.getSource().getEntity();
        float mult = 1.0F;
        int firepower = level(gun, GunEnchantments.FIREPOWER.get());
        mult += 0.08F * firepower;
        int executioner = level(gun, GunEnchantments.EXECUTIONER.get());
        if (executioner > 0 && target.getHealth() <= target.getMaxHealth() * 0.35F) {
            mult += 0.15F * executioner;
        }
        float distance = shooter.distanceTo(target);
        int longShot = level(gun, GunEnchantments.LONG_SHOT.get());
        if (longShot > 0) {
            mult += 0.15F * longShot * Math.max(0.0F, Math.min(1.0F, (distance - 16.0F) / 32.0F));
        }
        int pointBlank = level(gun, GunEnchantments.POINT_BLANK.get());
        if (pointBlank > 0 && distance <= 8.0F) {
            mult += 0.12F * pointBlank;
        }
        float amount = event.getAmount() * mult;
        event.setAmount(amount);

        int incendiary = level(gun, GunEnchantments.INCENDIARY.get());
        if (incendiary > 0) {
            target.setSecondsOnFire(3 * incendiary);
        }
        int frost = level(gun, GunEnchantments.FROSTBITE.get());
        if (frost > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 40 * frost, frost), shooter);
        }
        int toxic = level(gun, GunEnchantments.TOXIC.get());
        if (toxic > 0) {
            target.addEffect(new MobEffectInstance(MobEffects.POISON, 50 * toxic, toxic - 1), shooter);
        }
        int lifesteal = level(gun, GunEnchantments.LIFESTEAL.get());
        if (lifesteal > 0 && shooter.isAlive()) {
            shooter.heal(amount * 0.03F * lifesteal);
        }
        int thunder = level(gun, GunEnchantments.THUNDERSTRIKE.get());
        if (thunder > 0 && target.level() instanceof ServerLevel level) {
            long now = level.getGameTime();
            Long last = LAST_PROC.get(target);
            if ((last == null || last != now) && level.random.nextFloat() < 0.06F * thunder) {
                LAST_PROC.put(target, now);
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt != null) {
                    bolt.moveTo(target.position());
                    if (shooter instanceof ServerPlayer sp) {
                        bolt.setCause(sp);
                    }
                    level.addFreshEntity(bolt);
                }
            }
        }
    }

    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        LivingEntity target = event.getEntity();
        if (target.level().isClientSide) {
            return;
        }
        ItemStack gun = firedGun(event.getSource());
        if (gun == null || !(event.getSource().getEntity() instanceof ServerPlayer player)) {
            return;
        }
        int scavenger = level(gun, GunEnchantments.SCAVENGER.get());
        if (scavenger > 0 && player.getRandom().nextFloat() < Math.min(0.75F, 0.25F * scavenger)) {
            ResourceLocation gunId = TaczCompat.gunId(gun);
            ResourceLocation ammo = gunId == null ? null : TaczCompat.ammoOf(gunId);
            var ammoItem = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "ammo"));
            if (ammo != null && ammoItem != null && ammoItem != Items.AIR) {
                ItemStack rounds = new ItemStack(ammoItem, 1 + player.getRandom().nextInt(3 * scavenger));
                rounds.getOrCreateTag().putString("AmmoId", ammo.toString());
                if (!player.getInventory().add(rounds)) {
                    player.drop(rounds, false);
                }
            }
        }
        int bounty = level(gun, GunEnchantments.BOUNTY_HUNTER.get());
        if (bounty > 0 && target instanceof Enemy && !(target instanceof Player)) {
            double dollars = TycoonConfig.COMMON.bountyPerKill.get() * bounty;
            if (target.getType().is(Tags.EntityTypes.BOSSES)) {
                dollars *= 20.0D;
            }
            long paid = EconomyService.payForGoods(player.server, player.getUUID(), Money.toCents(dollars), 1.0D);
            if (paid > 0) {
                player.displayClientMessage(Component.translatable("message.tacztycoon.bounty", Money.format(paid))
                        .withStyle(ChatFormatting.GOLD), true);
                EconomyService.sync(player);
            }
        }
    }

    /** Gun + enchanted book in an anvil. TaCZ guns are not damageable, so vanilla anvil logic would refuse them. */
    @SubscribeEvent
    public static void onAnvil(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft();
        ItemStack right = event.getRight();
        if (!TaczCompat.isGun(left) || !right.is(Items.ENCHANTED_BOOK)) {
            return;
        }
        Map<Enchantment, Integer> current = new LinkedHashMap<>(EnchantmentHelper.getEnchantments(left));
        Map<Enchantment, Integer> book = EnchantmentHelper.getEnchantments(right);
        boolean changed = false;
        int cost = 0;
        for (Map.Entry<Enchantment, Integer> e : book.entrySet()) {
            Enchantment ench = e.getKey();
            if (!ench.canEnchant(left)) {
                continue;
            }
            boolean compatible = true;
            for (Enchantment other : current.keySet()) {
                if (other != ench && !ench.isCompatibleWith(other)) {
                    compatible = false;
                    break;
                }
            }
            if (!compatible) {
                cost++;
                continue;
            }
            int have = current.getOrDefault(ench, 0);
            int add = e.getValue();
            int level = have == add ? add + 1 : Math.max(have, add);
            level = Math.min(level, ench.getMaxLevel());
            if (level <= have) {
                continue;
            }
            current.put(ench, level);
            changed = true;
            int weight = switch (ench.getRarity()) {
                case COMMON -> 1;
                case UNCOMMON -> 1;
                case RARE -> 2;
                case VERY_RARE -> 4;
            };
            cost += weight * level;
        }
        if (!changed) {
            return;
        }
        ItemStack out = left.copy();
        EnchantmentHelper.setEnchantments(current, out);
        String name = event.getName();
        if (name != null && !name.isBlank() && !name.equals(left.getHoverName().getString())) {
            out.setHoverName(Component.literal(name));
            cost++;
        }
        event.setOutput(out);
        event.setCost(Math.max(1, cost));
        event.setMaterialCost(1);
    }
}
