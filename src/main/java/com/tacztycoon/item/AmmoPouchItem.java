package com.tacztycoon.item;

import com.tacztycoon.compat.TaczCompat;
import com.tacztycoon.menu.AmmoPouchMenu;
import com.tacztycoon.turret.TurretAmmo;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Direction;
import net.minecraft.core.NonNullList;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.SlotAccess;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.capabilities.ICapabilityProvider;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.items.ItemStackHandler;
import net.minecraftforge.network.NetworkHooks;
import net.minecraftforge.registries.ForgeRegistries;

import javax.annotation.Nullable;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;

/**
 * The Ammo Pouch: carries up to {@link #SLOTS} TaCZ ammo boxes.
 * <p>
 * Right-click to open it (a 3x3 grid that only takes ammo boxes), or, like a bundle, right-click an ammo box onto it in
 * your inventory to put the box in (right-click it with an empty hand to take the last box out). It exposes its boxes
 * as an item handler, so {@link com.tacztycoon.combat.BackpackAmmo} feeds the gun in your hand straight from it,
 * wherever the pouch sits in your inventory.
 * <p>
 * The boxes live in the pouch's own NBT ("Pouch"). While its menu is open, every access goes through that menu's one
 * handler (see {@link #open}), so reloading from the pouch at the same time can never duplicate or lose rounds.
 */
public class AmmoPouchItem extends Item {
    public static final int SLOTS = 9;
    private static final String TAG = "Pouch";
    /** Pouches with their menu open, by stack identity (ItemStack has no equals of its own). */
    private static final Map<ItemStack, Items> OPEN = Collections.synchronizedMap(new WeakHashMap<>());

    public AmmoPouchItem(Properties properties) {
        super(properties);
    }

    /** The pouch's boxes: the open menu's handler if it is open, else one reading and writing the pouch's NBT. */
    public static Items items(ItemStack pouch) {
        Items live = OPEN.get(pouch);
        return live != null ? live : new Items(pouch);
    }

    /** Whether the pouch's menu is open right now (its boxes then belong to the menu). */
    public static boolean isOpen(ItemStack pouch) {
        return OPEN.containsKey(pouch);
    }

    /** Called by the menu (server side) when it opens: from now on all access shares this handler. */
    public static Items open(ItemStack pouch) {
        Items items = items(pouch);
        OPEN.put(pouch, items);
        return items;
    }

    /** Called by the menu when it closes. */
    public static void close(ItemStack pouch, Items items) {
        items.save();
        OPEN.remove(pouch);
    }

    /** How many boxes the pouch holds, straight from its NBT (cheap: for the item bar). */
    public static int boxes(ItemStack pouch) {
        CompoundTag tag = pouch.getTag();
        if (tag == null || !tag.contains(TAG, Tag.TAG_COMPOUND)) {
            return 0;
        }
        return tag.getCompound(TAG).getList("Items", Tag.TAG_COMPOUND).size();
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            int slot = hand == InteractionHand.MAIN_HAND ? sp.getInventory().selected : Inventory.SLOT_OFFHAND;
            NetworkHooks.openScreen(sp, new SimpleMenuProvider((id, inv, p) -> new AmmoPouchMenu(id, inv, slot), stack.getHoverName()),
                    buf -> buf.writeVarInt(slot));
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ARMOR_EQUIP_LEATHER, SoundSource.PLAYERS, 0.5F, 1.15F);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Bundle-style: right-click an ammo box onto the pouch to put it in; right-click with an empty hand to take one out. */
    @Override
    public boolean overrideOtherStackedOnMe(ItemStack pouch, ItemStack other, Slot slot, ClickAction action, Player player,
                                            SlotAccess carried) {
        if (action != ClickAction.SECONDARY || !slot.allowModification(player) || OPEN.containsKey(pouch)) {
            return false;
        }
        Items items = items(pouch);
        if (other.isEmpty()) {
            for (int i = SLOTS - 1; i >= 0; i--) {
                ItemStack out = items.extractItem(i, 1, false);
                if (!out.isEmpty()) {
                    carried.set(out);
                    player.playSound(SoundEvents.BUNDLE_REMOVE_ONE, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
                    return true;
                }
            }
            return false;
        }
        if (!TurretAmmo.isBox(other)) {
            return false;
        }
        ItemStack left = ItemHandlerHelper.insertItemStacked(items, other.copy(), false);
        if (left.getCount() < other.getCount()) {
            carried.set(left);
            player.playSound(SoundEvents.BUNDLE_INSERT, 0.8F, 0.8F + player.level().getRandom().nextFloat() * 0.4F);
        }
        return true; // full: keep the box on the cursor rather than swapping it with the pouch
    }

    @Override
    public boolean isBarVisible(ItemStack stack) {
        return boxes(stack) > 0;
    }

    @Override
    public int getBarWidth(ItemStack stack) {
        return Math.round(13.0F * Math.min(SLOTS, boxes(stack)) / SLOTS);
    }

    @Override
    public int getBarColor(ItemStack stack) {
        return 0xD9A53A;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.tacztycoon.ammo_pouch.desc").withStyle(ChatFormatting.GRAY));
        Totals totals = Totals.of(items(stack));
        tooltip.add(Component.translatable("item.tacztycoon.ammo_pouch.boxes", totals.boxes, SLOTS).withStyle(ChatFormatting.GOLD));
        int shown = 0;
        for (Map.Entry<String, Long> e : totals.rounds.entrySet()) {
            if (shown++ == 6) {
                tooltip.add(Component.literal("  ...").withStyle(ChatFormatting.DARK_GRAY));
                break;
            }
            Component amount = e.getValue() < 0 ? Component.translatable("item.tacztycoon.ammo_pouch.unlimited")
                    : Component.literal(String.format("%,d", e.getValue()));
            tooltip.add(Component.translatable("item.tacztycoon.ammo_pouch.line", ammoName(e.getKey()), amount)
                    .withStyle(ChatFormatting.DARK_GRAY));
        }
        if (totals.boxes == 0) {
            tooltip.add(Component.translatable("item.tacztycoon.ammo_pouch.hint").withStyle(ChatFormatting.DARK_GRAY));
        }
    }

    /** "9mm Bullet" for "tacz:9mm"; "any ammo" for an all-types creative box. */
    public static Component ammoName(String ammoId) {
        if (ammoId.isEmpty()) {
            return Component.translatable("item.tacztycoon.ammo_pouch.any");
        }
        ItemStack rounds = rounds(ammoId);
        String key = rounds.isEmpty() ? null : TaczCompat.nameKey(rounds);
        return key != null ? Component.translatable(key) : Component.literal(ammoId);
    }

    /** One loose TaCZ round of a type (for names and icons); empty if TaCZ is missing. */
    public static ItemStack rounds(String ammoId) {
        Item item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "ammo"));
        if (item == null || item == net.minecraft.world.item.Items.AIR || ResourceLocation.tryParse(ammoId) == null) {
            return ItemStack.EMPTY;
        }
        ItemStack s = new ItemStack(item);
        s.getOrCreateTag().putString("AmmoId", ammoId);
        return s;
    }

    @Override
    public ICapabilityProvider initCapabilities(ItemStack stack, @Nullable CompoundTag nbt) {
        return new ICapabilityProvider() {
            @Override
            public <T> LazyOptional<T> getCapability(Capability<T> cap, @Nullable Direction side) {
                return ForgeCapabilities.ITEM_HANDLER.orEmpty(cap, LazyOptional.of(() -> items(stack)));
            }
        };
    }

    /** What the boxes in a pouch (or in the menu's slots) add up to. */
    public static final class Totals {
        public int boxes;
        /** Rounds by ammo id, in the order first seen; -1 means unlimited (a creative box); "" is an all-types box. */
        public final Map<String, Long> rounds = new LinkedHashMap<>();

        public static Totals of(net.minecraftforge.items.IItemHandler items) {
            Totals t = new Totals();
            for (int i = 0; i < items.getSlots(); i++) {
                t.add(items.getStackInSlot(i));
            }
            return t;
        }

        public void add(ItemStack box) {
            if (box.isEmpty()) {
                return;
            }
            boxes++;
            CompoundTag tag = box.getTag();
            if (tag == null) {
                return; // an empty, never-filled box
            }
            if (tag.getBoolean("AllTypeCreative")) {
                rounds.put("", -1L);
                return;
            }
            String id = tag.getString("AmmoId");
            if (id.isEmpty()) {
                return;
            }
            if (tag.getBoolean("Creative")) {
                rounds.put(id, -1L);
                return;
            }
            int n = tag.getInt("AmmoCount");
            if (n > 0 && rounds.getOrDefault(id, 0L) >= 0) {
                rounds.merge(id, (long) n, Long::sum);
            }
        }
    }

    /** The pouch's nine box slots, kept in its NBT. */
    public static final class Items extends ItemStackHandler {
        private final ItemStack pouch;

        Items(ItemStack pouch) {
            super(SLOTS);
            this.pouch = pouch;
            CompoundTag tag = pouch.getTag();
            if (tag != null && tag.contains(TAG, Tag.TAG_COMPOUND)) {
                super.deserializeNBT(tag.getCompound(TAG));
                if (stacks.size() != SLOTS) {
                    NonNullList<ItemStack> fixed = NonNullList.withSize(SLOTS, ItemStack.EMPTY);
                    for (int i = 0; i < Math.min(SLOTS, stacks.size()); i++) {
                        fixed.set(i, stacks.get(i));
                    }
                    stacks = fixed;
                }
            }
        }

        @Override
        public boolean isItemValid(int slot, ItemStack stack) {
            return TurretAmmo.isBox(stack);
        }

        @Override
        public int getSlotLimit(int slot) {
            return 1;
        }

        @Override
        protected void onContentsChanged(int slot) {
            save();
        }

        /** Writes the slots into the pouch (also catches boxes changed in place, e.g. topped up in the menu). */
        public void save() {
            boolean any = false;
            for (ItemStack s : stacks) {
                any |= !s.isEmpty();
            }
            if (any) {
                pouch.getOrCreateTag().put(TAG, serializeNBT());
            } else if (pouch.getTag() != null && pouch.getTag().contains(TAG)) {
                pouch.getTag().remove(TAG);
                if (pouch.getTag().isEmpty()) {
                    pouch.setTag(null);
                }
            }
        }
    }
}
