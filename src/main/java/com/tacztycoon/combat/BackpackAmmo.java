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
 * Ammo packed away in what you carry feeds your guns: Ammo Pouches, Ammo Pouches kept inside backpacks, and backpacks (any
 * item with an inventory, such as a Sophisticated Backpack) in your inventory, on your back in a Curios slot, or worn as
 * armour. {@link ReserveInvWrapper} lets TaCZ reload straight out of them: the pockets first, then pouches, then pouches
 * inside backpacks, then the backpacks' own ammo, and nothing is moved into the pockets. Boxes stay where they are and
 * just get lighter.
 *
 * <p>The gun HUD counts only the pockets, so the server also tells the client how many rounds the backpacks and pouches
 * hold; {@code AmmoReserveHud} adds them to the reserve TaCZ shows.
 *
 * <p>Only if the inventory cannot be widened (another Forge) are the rounds a gun is short moved into the pockets
 * before a reload, as before.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class BackpackAmmo {
    private static int logged;
    private static final java.util.Map<java.util.UUID, Long> TOLD_FULL = new java.util.HashMap<>();
    /** When rounds were last moved for a player: TaCZ takes them at the start of a reload, so wait for it to finish. */
    private static final java.util.Map<java.util.UUID, Long> LAST_PULL = new java.util.HashMap<>();
    /** The reserve last sent to each player's gun HUD. */
    private static final java.util.Map<java.util.UUID, String> SENT = new java.util.HashMap<>();
    /** TaCZ shows four digits of reserve ammo. */
    private static final int MAX_SHOWN = 9999;

    private BackpackAmmo() {
    }

    @SubscribeEvent
    public static void onTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer p) || p.tickCount % 10 != 0) {
            return;
        }
        ResourceLocation wanted = null;
        ItemStack gun = p.getMainHandItem();
        if (!p.isSpectator() && p.isAlive() && TycoonConfig.COMMON.backpackAmmo.get() && TaczCompat.isGun(gun)) {
            wanted = TurretAmmo.ammoFor(gun);
        }
        if (wanted != null && !ReserveInvWrapper.active(p)) {
            feed(p, gun, wanted); // the old way, only where TaCZ cannot be shown the backpacks
        }
        // the gun HUD counts only the pockets: tell the client what the backpacks and pouches add to it (and what kind,
        // so the client lets a reload start with empty pockets)
        int reserve = wanted == null ? 0 : reserve(p, wanted);
        String ammo = reserve > 0 ? wanted.toString() : "";
        String now = reserve + "|" + ammo;
        String sent = SENT.get(p.getUUID());
        if (sent == null ? reserve != 0 : !sent.equals(now)) {
            SENT.put(p.getUUID(), now);
            com.tacztycoon.network.TycoonNetwork.sendTo(p, new com.tacztycoon.network.AmmoReservePacket(reserve, ammo));
        }
    }

    @SubscribeEvent
    public static void onLogout(net.minecraftforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) {
        SENT.remove(event.getEntity().getUUID());
        LAST_PULL.remove(event.getEntity().getUUID());
        TOLD_FULL.remove(event.getEntity().getUUID());
    }

    /** Something the player carries that has an inventory: a backpack, an Ammo Pouch, or one kept inside a backpack. */
    private record Bag(ItemStack stack, IItemHandler items, @Nullable ItemStack outer, int slot, boolean worn) {
    }

    /**
     * What the player carries ammo in, in the order it is used: Ammo Pouches in the inventory or worn, then Ammo Pouches
     * kept inside backpacks, then the backpacks themselves (anything else with an inventory).
     */
    private static List<Bag> bags(ServerPlayer p) {
        Inventory inv = p.getInventory();
        List<ItemStack> carried = new ArrayList<>();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            carried.add(inv.getItem(i));
        }
        List<ItemStack> worn = com.tacztycoon.compat.CuriosCompat.worn(p);
        List<Bag> pouches = new ArrayList<>(), inside = new ArrayList<>(), packs = new ArrayList<>();
        for (int k = 0; k < carried.size() + worn.size(); k++) {
            boolean onBack = k >= carried.size();
            ItemStack bag = onBack ? worn.get(k - carried.size()) : carried.get(k);
            if (bag.isEmpty() || TaczCompat.isGun(bag) || TurretAmmo.isAmmo(bag)) {
                continue;
            }
            IItemHandler h = bag.getCapability(ForgeCapabilities.ITEM_HANDLER).resolve().orElse(null);
            if (h == null) {
                continue;
            }
            if (bag.getItem() instanceof com.tacztycoon.item.AmmoPouchItem) {
                pouches.add(new Bag(bag, h, null, -1, onBack));
                continue;
            }
            packs.add(new Bag(bag, h, null, -1, onBack));
            for (int slot = 0; slot < h.getSlots(); slot++) {
                ItemStack s = h.getStackInSlot(slot);
                if (s.getItem() instanceof com.tacztycoon.item.AmmoPouchItem && !com.tacztycoon.item.AmmoPouchItem.isOpen(s)) {
                    inside.add(new Bag(s, com.tacztycoon.item.AmmoPouchItem.items(s), bag, slot, onBack));
                }
            }
        }
        pouches.addAll(inside);
        pouches.addAll(packs);
        return pouches;
    }

    /** Rounds of the kind wanted in everything carried (not the pockets, which TaCZ counts itself); 9999 at most. */
    private static int reserve(ServerPlayer p, ResourceLocation wanted) {
        long n = 0;
        for (Bag b : bags(p)) {
            for (int slot = 0; slot < b.items().getSlots(); slot++) {
                int k = usable(b.items().getStackInSlot(slot), wanted);
                if (k == Integer.MAX_VALUE) {
                    return MAX_SHOWN;
                }
                n += k;
            }
        }
        return (int) Math.min(MAX_SHOWN, n);
    }

    /** Every round of the kind wanted in what is carried (not the pockets); -1 for a creative box (never runs out). */
    static long stock(ServerPlayer p, ResourceLocation wanted) {
        long n = 0;
        for (Bag b : bags(p)) {
            for (int slot = 0; slot < b.items().getSlots(); slot++) {
                int k = usable(b.items().getStackInSlot(slot), wanted);
                if (k == Integer.MAX_VALUE) {
                    return -1;
                }
                n += k;
            }
        }
        return n;
    }

    /**
     * Takes rounds TaCZ has just loaded into the gun out of what is carried: pouches, then pouches inside backpacks, then
     * the backpacks' own ammo. Returns how many it found.
     */
    static int take(ServerPlayer p, ResourceLocation wanted, int count) {
        int got = 0;
        Bag from = null;
        for (Bag bag : bags(p)) {
            if (got >= count) {
                break;
            }
            int n = bag.outer() == null ? pull(bag.items(), wanted, count - got) : pullInside(bag, wanted, count - got);
            if (n > 0 && from == null) {
                from = bag;
            }
            got += n;
        }
        if (got > 0 && from != null && logged++ < 10) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon: {} reloaded {} {} rounds straight from their {}{}{}", p.getScoreboardName(), got, wanted,
                    from.stack().getHoverName().getString(), from.outer() != null ? " (inside the " + from.outer().getHoverName().getString() + ")" : "",
                    from.worn() ? " (worn on the back)" : "");
        }
        return got;
    }

    private static void feed(ServerPlayer p, ItemStack gun, ResourceLocation wanted) {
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
        List<Bag> bags = bags(p);
        int room = room(inv, rounds);
        if (room <= 0) {
            Bag bag = firstWith(bags, wanted);
            if (bag != null) {
                Long last = TOLD_FULL.get(p.getUUID());
                if (last == null || now - last > 600L || now < last) {
                    TOLD_FULL.put(p.getUUID(), now);
                    p.displayClientMessage(Component.translatable("message.tacztycoon.backpack_full", ammoName(wanted),
                                    (bag.outer() != null ? bag.outer() : bag.stack()).getHoverName())
                            .withStyle(ChatFormatting.YELLOW), true);
                }
            }
            return;
        }
        need = Math.min(need, room);
        int got = 0;
        Bag from = null;
        for (Bag bag : bags) {
            if (got >= need) {
                break;
            }
            int n;
            if (bag.outer() == null) {
                n = pull(bag.items(), wanted, need - got);
            } else {
                n = pullInside(bag, wanted, need - got);
            }
            if (n > 0 && from == null) {
                from = bag;
            }
            got += n;
        }
        if (got <= 0 || from == null) {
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
        p.displayClientMessage(Component.translatable("message.tacztycoon.backpack_ammo", got, ammoName(wanted), from.stack().getHoverName())
                .withStyle(ChatFormatting.GRAY), true);
        if (logged++ < 10) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon: {} took {} {} rounds out of their {}{}{}{}", p.getScoreboardName(), got, wanted,
                    from.stack().getHoverName().getString(), from.outer() != null ? " (inside the " + from.outer().getHoverName().getString() + ")" : "",
                    from.worn() ? " (worn on the back)" : "", into);
        }
    }

    /**
     * Takes rounds out of an Ammo Pouch kept inside a backpack: the boxes are taken out of a copy of the pouch, which then
     * goes back into the backpack's slot (so the backpack saves it). If it cannot go back, nothing was taken.
     */
    private static int pullInside(Bag bag, ResourceLocation wanted, int max) {
        ItemStack copy = bag.stack().copy();
        com.tacztycoon.item.AmmoPouchItem.Items items = com.tacztycoon.item.AmmoPouchItem.items(copy);
        int n = pull(items, wanted, max);
        if (n <= 0) {
            return 0;
        }
        items.save();
        IItemHandler outer = bag.outer().getCapability(ForgeCapabilities.ITEM_HANDLER).resolve().orElse(null);
        if (outer == null || outer.getStackInSlot(bag.slot()) != bag.stack() && !ItemStack.matches(outer.getStackInSlot(bag.slot()), bag.stack())) {
            return 0; // the backpack changed under us
        }
        if (outer instanceof IItemHandlerModifiable m) {
            m.setStackInSlot(bag.slot(), copy);
            return n;
        }
        ItemStack out = outer.extractItem(bag.slot(), 1, false);
        if (out.isEmpty()) {
            return 0;
        }
        ItemStack left = outer.insertItem(bag.slot(), copy, false);
        if (!left.isEmpty()) {
            outer.insertItem(bag.slot(), out, false); // could not swap it: put the pouch back as it was
            return 0;
        }
        return n;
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

    /** The first carried bag (or pouch inside one) that holds the ammo wanted (for telling the player their pockets are full). */
    @Nullable
    private static Bag firstWith(List<Bag> bags, ResourceLocation wanted) {
        for (Bag bag : bags) {
            for (int slot = 0; slot < bag.items().getSlots(); slot++) {
                if (usable(bag.items().getStackInSlot(slot), wanted) > 0) {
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
