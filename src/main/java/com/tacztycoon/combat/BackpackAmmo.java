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
import java.util.ArrayList;
import java.util.List;

/**
 * TaCZ reloads only from the player's own inventory, so ammo packed away in a backpack sat there useless. While you hold a
 * gun that is not full and your pockets hold less than it needs, the rounds it is short are moved out of the ammo and ammo
 * boxes inside what you carry: Ammo Pouches first, then backpacks (any item with an inventory, such as a Sophisticated
 * Backpack), in your inventory, on your back in a Curios slot, or worn as armour. The rounds go into a free slot, onto
 * rounds of the same kind, or into an empty off hand; with nowhere to put them you are told to make room. Boxes stay in
 * the backpack and just get lighter.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class BackpackAmmo {
    private static int logged;
    private static final java.util.Map<java.util.UUID, Long> TOLD_FULL = new java.util.HashMap<>();
    /** When rounds were last moved for a player: TaCZ takes them at the start of a reload, so wait for it to finish. */
    private static final java.util.Map<java.util.UUID, Long> LAST_PULL = new java.util.HashMap<>();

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
        int loaded = tag == null ? 0 : tag.getInt("GunCurrentAmmoCount");
        if (loaded >= mag) {
            return; // full: nothing to reload yet
        }
        Inventory inv = p.getInventory();
        int pockets = 0;
        for (int i = 0; i < inv.getContainerSize(); i++) {
            int n = usable(inv.getItem(i), wanted);
            if (n == Integer.MAX_VALUE) {
                return; // a creative box: never short
            }
            pockets += n;
        }
        int need = mag - loaded - pockets;
        if (need <= 0) {
            return; // the pockets already hold enough for a full magazine
        }
        long now = p.level().getGameTime();
        Long lastPull = LAST_PULL.get(p.getUUID());
        if (lastPull != null && now - lastPull < 80L && now >= lastPull) {
            return; // a reload is likely under way with the rounds just moved
        }
        ItemStack rounds = rounds(wanted, 1);
        if (rounds == null) {
            return;
        }
        // what there is to carry it in: Ammo Pouches first (that is what they are for), then anything else with an inventory
        List<ItemStack> carried = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            carried.add(inv.getItem(i));
        }
        List<ItemStack> worn = com.tacztycoon.compat.CuriosCompat.worn(p);
        carried.addAll(worn);
        int room = room(inv, rounds);
        if (room <= 0) {
            ItemStack bag = firstWith(carried, wanted);
            if (bag != null) {
                Long last = TOLD_FULL.get(p.getUUID());
                if (last == null || now - last > 600L || now < last) {
                    TOLD_FULL.put(p.getUUID(), now);
                    p.displayClientMessage(Component.translatable("message.tacztycoon.backpack_full", ammoName(wanted), bag.getHoverName())
                            .withStyle(ChatFormatting.YELLOW), true);
                }
            }
            return;
        }
        need = Math.min(need, room);
        int got = 0;
        ItemStack from = ItemStack.EMPTY;
        for (int pass = 0; pass < 2 && got < need; pass++) {
            for (ItemStack bag : carried) {
                if (got >= need) {
                    break;
                }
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
        LAST_PULL.put(p.getUUID(), now);
        String into = "";
        rounds.setCount(got);
        inv.add(rounds); // onto rounds of the same kind, then into free slots
        if (!rounds.isEmpty() && inv.offhand.get(0).isEmpty()) {
            inv.offhand.set(0, rounds.copy());
            rounds.setCount(0);
            into = " (into the off hand)";
        }
        if (!rounds.isEmpty()) {
            p.drop(rounds, false); // should not happen (the room was counted), but never lose rounds
        }
        p.displayClientMessage(Component.translatable("message.tacztycoon.backpack_ammo", got, ammoName(wanted), from.getHoverName())
                .withStyle(ChatFormatting.GRAY), true);
        if (logged++ < 10) {
            boolean onBack = false;
            for (ItemStack w : worn) {
                onBack |= w == from;
            }
            TaczTycoon.LOGGER.info("TaCZ Tycoon: {} took {} {} rounds out of their {}{}{}", p.getScoreboardName(), got, wanted,
                    from.getHoverName().getString(), onBack ? " (worn on the back)" : "", into);
        }
    }

    /** TaCZ names its rounds on the client, so this is the ammo's own translation key (e.g. "tacz.ammo.9mm.name"). */
    private static Component ammoName(ResourceLocation wanted) {
        ItemStack one = rounds(wanted, 1);
        if (one == null) {
            return Component.literal(wanted.getPath());
        }
        String key = TaczCompat.nameKey(one);
        return key != null ? Component.translatable(key) : one.getHoverName();
    }

    /** How many rounds the pockets can take: onto rounds of the same kind, into free slots, or an empty off hand. */
    private static int room(Inventory inv, ItemStack rounds) {
        int max = rounds.getMaxStackSize(), room = 0;
        for (ItemStack s : inv.items) {
            if (s.isEmpty()) {
                room += max;
            } else if (ItemStack.isSameItemSameTags(s, rounds)) {
                room += Math.max(0, max - s.getCount());
            }
        }
        if (inv.offhand.get(0).isEmpty()) {
            room += max;
        }
        return room;
    }

    /** The first carried bag that holds the ammo wanted (for telling the player their pockets are full). */
    @Nullable
    private static ItemStack firstWith(List<ItemStack> carried, ResourceLocation wanted) {
        for (ItemStack bag : carried) {
            if (bag.isEmpty() || TaczCompat.isGun(bag) || TurretAmmo.isAmmo(bag)) {
                continue;
            }
            IItemHandler h = bag.getCapability(ForgeCapabilities.ITEM_HANDLER).resolve().orElse(null);
            if (h == null) {
                continue;
            }
            for (int slot = 0; slot < h.getSlots(); slot++) {
                ItemStack s = h.getStackInSlot(slot);
                if (TurretAmmo.fits(s, wanted) && (TurretAmmo.isRounds(s) || usable(s, wanted) > 0)) {
                    return bag;
                }
            }
        }
        return null;
    }

    /** How many rounds of the kind wanted a stack in the pockets holds for TaCZ (MAX_VALUE for a creative box). */
    private static int usable(ItemStack s, ResourceLocation wanted) {
        if (!TurretAmmo.fits(s, wanted)) {
            return 0;
        }
        if (TurretAmmo.isRounds(s)) {
            return s.getCount();
        }
        CompoundTag t = s.getTag();
        if (t == null) {
            return 0;
        }
        if (t.getBoolean("Creative") || t.getBoolean("AllTypeCreative")) {
            return Integer.MAX_VALUE;
        }
        return Math.max(0, t.getInt("AmmoCount"));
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
