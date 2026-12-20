package com.tacztycoon.combat;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.entity.enemy.EnemyGuns;
import com.tacztycoon.turret.TurretAmmo;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.IItemHandlerModifiable;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;

/**
 * TaCZ reloads only from the player's own inventory, so ammo packed away in a backpack sat there useless. While you hold a
 * gun that is not full and your pockets have nothing it takes, a magazine's worth of rounds is moved out of the ammo and
 * ammo boxes inside the backpacks you carry (any item with an inventory: Sophisticated Backpacks and the like). Boxes stay
 * in the backpack and just get lighter.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class BackpackAmmo {
    private static int logged;

    private BackpackAmmo() {
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || p.tickCount % 10 != 0
                || p.isSpectator() || !p.isAlive() || !TycoonConfig.COMMON.backpackAmmo.get()) {
            return;
        }
        ItemStack gun = p.getMainHandItem();
        if (!TaczCompat.isGun(gun)) {
            return;
        }
        ResourceLocation wanted = TurretAmmo.ammoFor(gun);
        if (wanted == null) {
            return;
        }
        int mag = EnemyGuns.magazine(gun);
        CompoundTag tag = gun.getTag();
        if (tag != null && tag.getInt("GunCurrentAmmoCount") >= mag) {
            return; // full: nothing to reload yet
        }
        Inventory inv = p.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (usable(inv.getItem(i), wanted)) {
                return; // the pockets already have something it takes
            }
        }
        if (inv.getFreeSlot() < 0) {
            return;
        }
        ItemStack rounds = rounds(wanted, 1);
        if (rounds == null) {
            return;
        }
        int need = Math.max(1, Math.min(mag, rounds.getMaxStackSize()));
        int got = 0;
        ItemStack from = ItemStack.EMPTY;
        // Ammo Pouches first (that is what they are for), then anything else that carries items (backpacks)
        for (int pass = 0; pass < 2 && got < need; pass++) {
            for (int i = 0; i < inv.getContainerSize() && got < need; i++) {
                ItemStack bag = inv.getItem(i);
                if (bag.isEmpty() || TaczCompat.isGun(bag) || TurretAmmo.isAmmo(bag)
                        || (bag.getItem() instanceof com.tacztycoon.item.AmmoPouchItem) != (pass == 0)) {
                    continue;
                }
                IItemHandler h = bag.getCapability(ForgeCapabilities.ITEM_HANDLER).resolve().orElse(null);
                if (h != null) {
                    int n = pull(h, wanted, need - got);
                    if (n > 0 && from.isEmpty()) {
                        from = bag;
                    }
                    got += n;
                }
            }
        }
        if (got <= 0) {
            return;
        }
        rounds.setCount(got);
        if (!inv.add(rounds) && !rounds.isEmpty()) {
            p.drop(rounds, false); // should not happen (a free slot was checked), but never lose rounds
        }
        // TaCZ names its rounds on the client, so send the ammo's own translation key (e.g. "tacz.ammo.9mm.name")
        ItemStack one = rounds(wanted, 1);
        String key = com.tacztycoon.compat.TaczCompat.nameKey(one);
        Component name = key != null ? Component.translatable(key) : one.getHoverName();
        p.displayClientMessage(Component.translatable("message.tacztycoon.backpack_ammo", got, name, from.getHoverName())
                .withStyle(ChatFormatting.GRAY), true);
        if (logged++ < 10) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon: {} took {} {} rounds out of their {}", p.getScoreboardName(), got, wanted,
                    from.getHoverName().getString());
        }
    }

    /** Something in the pockets TaCZ would reload from: loose rounds, or a box with rounds left (or a creative box). */
    private static boolean usable(ItemStack s, ResourceLocation wanted) {
        if (!TurretAmmo.fits(s, wanted)) {
            return false;
        }
        if (TurretAmmo.isRounds(s)) {
            return s.getCount() > 0;
        }
        CompoundTag t = s.getTag();
        return t != null && (t.getBoolean("Creative") || t.getBoolean("AllTypeCreative") || t.getInt("AmmoCount") > 0);
    }

    /** Takes up to {@code max} rounds out of a backpack: loose rounds first, then out of boxes. */
    private static int pull(IItemHandler h, ResourceLocation wanted, int max) {
        int got = 0;
        for (int slot = 0; slot < h.getSlots() && got < max; slot++) {
            ItemStack s = h.getStackInSlot(slot);
            if (TurretAmmo.isRounds(s) && TurretAmmo.fits(s, wanted)) {
                got += h.extractItem(slot, max - got, false).getCount();
            }
        }
        for (int slot = 0; slot < h.getSlots() && got < max; slot++) {
            ItemStack s = h.getStackInSlot(slot);
            if (!TurretAmmo.isBox(s) || !TurretAmmo.fits(s, wanted) || s.getCount() != 1 || !s.hasTag()) {
                continue;
            }
            CompoundTag t = s.getTag();
            if (t.getBoolean("Creative") || t.getBoolean("AllTypeCreative")) {
                return max; // a creative box never runs dry
            }
            int inBox = t.getInt("AmmoCount");
            int n = Math.min(max - got, inBox);
            if (n <= 0) {
                continue;
            }
            ItemStack lighter = s.copy();
            lighter.getOrCreateTag().putInt("AmmoCount", inBox - n);
            if (h instanceof IItemHandlerModifiable m) {
                m.setStackInSlot(slot, lighter);
            } else {
                ItemStack out = h.extractItem(slot, 1, false);
                if (out.isEmpty()) {
                    continue;
                }
                ItemStack left = h.insertItem(slot, lighter, false);
                if (!left.isEmpty()) {
                    h.insertItem(slot, out, false); // could not swap it: put the box back as it was
                    continue;
                }
            }
            got += n;
        }
        return got;
    }

    /** Loose TaCZ rounds of a type. */
    @Nullable
    private static ItemStack rounds(ResourceLocation ammo, int count) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "ammo"));
        if (item == null || item == net.minecraft.world.item.Items.AIR) {
            return null;
        }
        ItemStack s = new ItemStack(item, count);
        s.getOrCreateTag().putString("AmmoId", ammo.toString());
        return s;
    }
}
