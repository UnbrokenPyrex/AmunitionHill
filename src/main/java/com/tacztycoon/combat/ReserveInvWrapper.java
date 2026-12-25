package com.tacztycoon.combat;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.turret.TurretAmmo;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.items.wrapper.PlayerInvWrapper;
import net.minecraftforge.registries.ForgeRegistries;
import org.jetbrains.annotations.NotNull;

import javax.annotation.Nullable;
import java.lang.reflect.Field;

/**
 * Lets TaCZ reload straight out of backpacks and Ammo Pouches, with nothing moved into the pockets.
 *
 * <p>TaCZ looks for ammo (to start a reload, and to take the rounds when it ends) in the player's item handler: the
 * pockets, armour and off hand. This wraps that handler with one more slot after them. While the player holds a gun, the
 * slot shows a TaCZ ammo box holding every round of the gun's kind in the backpacks and pouches they carry. TaCZ empties
 * the pockets first, then takes the rest out of that box; the rounds it took are then taken out of the pouches and
 * backpacks themselves (pouches first, then pouches kept inside backpacks, then the backpacks' own ammo), the same tick.
 * Nothing can be put into the slot or taken out of it as an item, so other mods see an ordinary inventory.
 *
 * <p>On the client the slot shows what the server last said the backpacks hold ({@code AmmoReservePacket}), so TaCZ lets a
 * reload start with empty pockets.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class ReserveInvWrapper implements IItemHandlerModifiable {
    /** What the server last told this client: rounds in backpacks and pouches for the gun in hand, and their kind. */
    private static volatile int clientRounds;
    @Nullable
    private static volatile String clientAmmo;
    @Nullable
    private static Field joined;
    private static boolean looked;
    private static boolean failed;
    private static int logged;

    private final Player player;
    private final IItemHandlerModifiable base;
    /** The ammo box last shown in the extra slot, how many rounds it showed, of what, for which gun and tick. */
    private ItemStack shown = ItemStack.EMPTY;
    private int shownCount;
    @Nullable
    private ResourceLocation shownAmmo;
    private long shownTick = Long.MIN_VALUE;
    private ItemStack shownGun = ItemStack.EMPTY;

    private ReserveInvWrapper(Player player) {
        this.player = player;
        this.base = new PlayerInvWrapper(player.getInventory());
    }

    public static void setClient(int rounds, String ammo) {
        clientRounds = Math.max(0, rounds);
        clientAmmo = ammo == null || ammo.isEmpty() ? null : ammo;
    }

    public static int clientRounds() {
        return clientRounds;
    }

    /** Whether this player's item handler is wrapped (if not, the old way is used: rounds moved into the pockets). */
    public static boolean active(Player p) {
        return of(p) != null;
    }

    @Nullable
    private static ReserveInvWrapper of(Player p) {
        if (joined == null) {
            return null;
        }
        try {
            Object lo = joined.get(p);
            if (lo instanceof LazyOptional<?> l) {
                Object h = l.resolve().orElse(null);
                if (h instanceof ReserveInvWrapper w) {
                    return w;
                }
            }
        } catch (ReflectiveOperationException | RuntimeException ignored) {
            // treated as not wrapped
        }
        return null;
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getEntity() instanceof Player p) {
            install(p);
        }
    }

    private static void install(Player p) {
        if (!looked) {
            looked = true;
            try {
                Field f = Player.class.getDeclaredField("playerJoinedHandler"); // added by Forge: the same name in every environment
                if (f.getType() != LazyOptional.class) {
                    throw new NoSuchFieldException("playerJoinedHandler is a " + f.getType().getName());
                }
                f.setAccessible(true);
                joined = f;
                TaczTycoon.LOGGER.info("TaCZ Tycoon: guns reload straight out of backpacks and Ammo Pouches");
            } catch (ReflectiveOperationException | RuntimeException e) {
                failed = true;
                TaczTycoon.LOGGER.warn("TaCZ Tycoon: the player inventory cannot be widened ({}): backpack rounds are moved into the pockets for reloads",
                        e.getMessage());
            }
        }
        if (failed || joined == null || of(p) != null) {
            return;
        }
        try {
            ReserveInvWrapper w = new ReserveInvWrapper(p);
            joined.set(p, LazyOptional.of(() -> w));
        } catch (ReflectiveOperationException | RuntimeException e) {
            failed = true;
            joined = null;
            TaczTycoon.LOGGER.warn("TaCZ Tycoon: the player inventory cannot be widened ({}): backpack rounds are moved into the pockets for reloads",
                    e.getMessage());
        }
    }

    /** Rounds TaCZ took out of the box this tick come out of the backpacks before anything else happens. */
    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || joined == null) {
            return;
        }
        for (ServerPlayer p : event.getServer().getPlayerList().getPlayers()) {
            ReserveInvWrapper w = of(p);
            if (w != null) {
                w.settle();
            }
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        ReserveInvWrapper w = of(event.getEntity());
        if (w != null) {
            w.settle();
        }
    }

    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        ReserveInvWrapper w = of(event.getOriginal());
        if (w != null) {
            w.settle();
        }
        install(event.getEntity());
    }

    private int extra() {
        return base.getSlots();
    }

    @Override
    public int getSlots() {
        return base.getSlots() + 1;
    }

    @Override
    public @NotNull ItemStack getStackInSlot(int slot) {
        return slot < extra() ? base.getStackInSlot(slot) : box();
    }

    @Override
    public @NotNull ItemStack insertItem(int slot, @NotNull ItemStack stack, boolean simulate) {
        return slot < extra() ? base.insertItem(slot, stack, simulate) : stack;
    }

    @Override
    public @NotNull ItemStack extractItem(int slot, int amount, boolean simulate) {
        return slot < extra() ? base.extractItem(slot, amount, simulate) : ItemStack.EMPTY;
    }

    @Override
    public int getSlotLimit(int slot) {
        return slot < extra() ? base.getSlotLimit(slot) : 1;
    }

    @Override
    public boolean isItemValid(int slot, @NotNull ItemStack stack) {
        return slot < extra() && base.isItemValid(slot, stack);
    }

    @Override
    public void setStackInSlot(int slot, @NotNull ItemStack stack) {
        if (slot < extra()) {
            base.setStackInSlot(slot, stack);
        }
    }

    /** The ammo box standing for the backpacks' rounds (rebuilt once a tick, or when the gun in hand changes). */
    private ItemStack box() {
        settle();
        long now = player.level().getGameTime();
        ItemStack gun = player.getMainHandItem();
        if (now == shownTick && gun == shownGun) {
            return shown;
        }
        shownTick = now;
        shownGun = gun;
        shown = ItemStack.EMPTY;
        shownAmmo = null;
        shownCount = 0;
        if (!player.isAlive() || player.isSpectator() || !TaczCompat.isGun(gun)) {
            return shown;
        }
        long rounds;
        ResourceLocation ammo;
        if (player.level().isClientSide) {
            String a = clientAmmo;
            if (!player.isLocalPlayer() || a == null || clientRounds <= 0) {
                return shown;
            }
            ammo = ResourceLocation.tryParse(a);
            rounds = clientRounds >= 9999 ? -1 : clientRounds;
        } else {
            if (!(player instanceof ServerPlayer sp) || !TycoonConfig.COMMON.backpackAmmo.get()) {
                return shown;
            }
            ammo = TurretAmmo.ammoFor(gun);
            rounds = ammo == null ? 0 : BackpackAmmo.stock(sp, ammo);
        }
        if (ammo == null || rounds == 0) {
            return shown;
        }
        var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "ammo_box"));
        if (item == null || item == Items.AIR) {
            return shown;
        }
        ItemStack b = new ItemStack(item);
        CompoundTag tag = b.getOrCreateTag();
        tag.putString("AmmoId", ammo.toString());
        if (rounds < 0) {
            tag.putBoolean("Creative", true); // a creative box in a backpack: never runs out
            tag.putInt("AmmoCount", Integer.MAX_VALUE);
        } else {
            shownCount = (int) Math.min(1_000_000L, rounds);
            tag.putInt("AmmoCount", shownCount);
        }
        shown = b;
        shownAmmo = ammo;
        return shown;
    }

    /** Takes what TaCZ used out of the box shown out of the backpacks and pouches themselves (server only). */
    private void settle() {
        if (shown.isEmpty() || shownAmmo == null || player.level().isClientSide || !(player instanceof ServerPlayer sp)) {
            return;
        }
        CompoundTag tag = shown.getTag();
        if (tag == null || tag.getBoolean("Creative")) {
            return;
        }
        int left = Math.max(0, tag.getInt("AmmoCount"));
        int used = shownCount - left;
        if (used <= 0) {
            return;
        }
        shownCount = left;
        int took = BackpackAmmo.take(sp, shownAmmo, used);
        if (took < used && logged++ < 10) {
            TaczTycoon.LOGGER.warn("TaCZ Tycoon: {} reloaded {} rounds but only {} were left in their backpacks", sp.getScoreboardName(), used, took);
        }
    }

    /** For tests: the handler TaCZ sees for a player. */
    public static IItemHandler handlerOf(Player p) {
        ReserveInvWrapper w = of(p);
        return w != null ? w : new PlayerInvWrapper(p.getInventory());
    }
}
