package com.tacztycoon.block;

import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Money;
import com.tacztycoon.economy.PriceTable;
import com.tacztycoon.registry.ModBlockEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;

import javax.annotation.Nonnull;
import javax.annotation.Nullable;
import java.util.UUID;

public class ShippingCrateBlockEntity extends BlockEntity {
    @Nullable
    private UUID owner;
    private String ownerName = "";
    private long totalPaid;
    private double carry;
    private boolean needsSync;
    private int soundCooldown;

    private final IItemHandler handler = new CrateHandler();
    private LazyOptional<IItemHandler> handlerCap = LazyOptional.of(() -> handler);

    public ShippingCrateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.SHIPPING_CRATE.get(), pos, state);
    }

    public long totalPaid() {
        return totalPaid;
    }

    @javax.annotation.Nullable
    public UUID owner() {
        return owner;
    }

    public void setOwner(UUID owner, String name) {
        this.owner = owner;
        this.ownerName = name == null ? "" : name;
        setChanged();
    }

    /** Sells the stack for the owner. Returns what could not be sold (the stack itself if unsellable). */
    public ItemStack ship(ItemStack stack, boolean simulate) {
        if (stack.isEmpty() || owner == null || level == null || level.isClientSide) {
            return stack;
        }
        long base = PriceTable.server().stackCents(stack);
        if (base <= 0) {
            return stack;
        }
        if (!simulate) {
            MinecraftServer server = level.getServer();
            if (server == null) {
                return stack;
            }
            double rate = TycoonConfig.COMMON.shippingCrateRate.get()
                    + (com.tacztycoon.economy.Bank.get(server).perk(owner, com.tacztycoon.economy.Licenses.LOGISTICS) > 0 ? 0.10D : 0.0D);
            double exact = base * rate + carry;
            long rounded = (long) Math.floor(exact);
            carry = exact - rounded;
            totalPaid += EconomyService.payForGoods(server, owner, rounded, 1.0D, com.tacztycoon.economy.IncomeLog.Source.CRATES);
            com.tacztycoon.orders.Orders.get(server).deliver(server, owner, stack);
            needsSync = true;
            setChanged();
        }
        return ItemStack.EMPTY;
    }

    public void onPlayerUse(Player player, InteractionHand hand) {
        ItemStack held = player.getItemInHand(hand);
        boolean isOwner = owner == null || owner.equals(player.getUUID());
        if (!held.isEmpty() && PriceTable.server().isSellable(held)) {
            if (!isOwner) {
                player.displayClientMessage(Component.translatable("message.tacztycoon.crate_not_owner", ownerName)
                        .withStyle(ChatFormatting.RED), true);
                return;
            }
            if (owner == null) {
                setOwner(player.getUUID(), player.getGameProfile().getName());
            }
            long before = totalPaid;
            player.setItemInHand(hand, ship(held.copy(), false));
            player.displayClientMessage(Component.translatable("message.tacztycoon.crate_shipped", Money.format(totalPaid - before))
                    .withStyle(ChatFormatting.GREEN), true);
            return;
        }
        int pct = (int) Math.round(TycoonConfig.COMMON.shippingCrateRate.get() * 100.0D);
        player.displayClientMessage(Component.translatable("message.tacztycoon.crate_status",
                ownerName.isEmpty() ? "-" : ownerName, Money.format(totalPaid), pct).withStyle(ChatFormatting.GOLD), false);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ShippingCrateBlockEntity crate) {
        if (crate.soundCooldown > 0) {
            crate.soundCooldown--;
        }
        if (!crate.needsSync || level.getGameTime() % 20L != 0L) {
            return;
        }
        crate.needsSync = false;
        MinecraftServer server = level.getServer();
        if (server != null && crate.owner != null) {
            ServerPlayer player = server.getPlayerList().getPlayer(crate.owner);
            if (player != null) {
                EconomyService.sync(player);
                com.tacztycoon.advancement.TycoonTrigger.fire(player, "sell", crate.totalPaid);
            }
        }
        if (crate.soundCooldown <= 0) {
            level.playSound(null, pos, com.tacztycoon.registry.ModSounds.SALE.get(), SoundSource.BLOCKS, 0.35F, 1.1F);
            crate.soundCooldown = 60;
        }
    }

    @Override
    public <T> LazyOptional<T> getCapability(@Nonnull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            return handlerCap.cast();
        }
        return super.getCapability(cap, side);
    }

    @Override
    public void invalidateCaps() {
        super.invalidateCaps();
        handlerCap.invalidate();
    }

    @Override
    public void reviveCaps() {
        super.reviveCaps();
        handlerCap = LazyOptional.of(() -> handler);
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (owner != null) {
            tag.putUUID("Owner", owner);
        }
        tag.putString("OwnerName", ownerName);
        tag.putLong("TotalPaid", totalPaid);
        tag.putDouble("Carry", carry);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        owner = tag.hasUUID("Owner") ? tag.getUUID("Owner") : null;
        ownerName = tag.getString("OwnerName");
        totalPaid = tag.getLong("TotalPaid");
        carry = tag.getDouble("Carry");
    }

    /** One virtual slot that is always empty and swallows anything sellable. */
    private final class CrateHandler implements IItemHandler {
        @Override
        public int getSlots() {
            return 1;
        }

        @Nonnull
        @Override
        public ItemStack getStackInSlot(int slot) {
            return ItemStack.EMPTY;
        }

        @Nonnull
        @Override
        public ItemStack insertItem(int slot, @Nonnull ItemStack stack, boolean simulate) {
            return ship(stack, simulate);
        }

        @Nonnull
        @Override
        public ItemStack extractItem(int slot, int amount, boolean simulate) {
            return ItemStack.EMPTY;
        }

        @Override
        public int getSlotLimit(int slot) {
            return 64;
        }

        @Override
        public boolean isItemValid(int slot, @Nonnull ItemStack stack) {
            return owner != null && PriceTable.server().isSellable(stack);
        }
    }
}
