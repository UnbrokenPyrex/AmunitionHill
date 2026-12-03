package com.tacztycoon.item;

import com.tacztycoon.economy.Bank;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Money;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Loose cash found in the world. Right-click to put it in the bank (sneak: the whole stack). */
public class CashItem extends Item {
    private final long cents;

    public CashItem(Properties properties, long cents) {
        super(properties);
        this.cents = cents;
    }

    public long cents() {
        return cents;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            int n = player.isShiftKeyDown() ? stack.getCount() : 1;
            long total = cents * n;
            Bank.get(sp.server).deposit(sp.getUUID(), total, true);
            EconomyService.sync(sp);
            sp.displayClientMessage(Component.translatable("message.tacztycoon.cash_deposited", Money.format(total))
                    .withStyle(ChatFormatting.GREEN), true);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.4F);
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.EXPERIENCE_ORB_PICKUP, SoundSource.PLAYERS, 0.5F, 1.6F);
            if (!player.getAbilities().instabuild) {
                stack.shrink(n);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("tooltip.tacztycoon.cash_value", Money.format(cents))
                .withStyle(ChatFormatting.GREEN));
        tooltip.add(Component.translatable("tooltip.tacztycoon.cash_use").withStyle(ChatFormatting.GRAY));
    }
}
