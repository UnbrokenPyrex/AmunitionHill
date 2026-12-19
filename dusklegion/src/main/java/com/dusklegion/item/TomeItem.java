package com.dusklegion.item;

import com.dusklegion.data.DuskData;
import com.dusklegion.data.Profile;
import com.dusklegion.progress.Ascension;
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
import java.util.Arrays;
import java.util.List;

/** Read it to take back every stat point, to spend them again. Used up. */
public class TomeItem extends Item {
    public TomeItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            Profile p = DuskData.profile(sp.server, sp.getUUID());
            int spent = Arrays.stream(p.stats).sum();
            if (spent == 0) {
                sp.displayClientMessage(Component.translatable("message.dusklegion.tome_nothing"), true);
                return InteractionResultHolder.fail(stack);
            }
            Arrays.fill(p.stats, 0);
            p.points += spent;
            Ascension.applyStats(sp, p);
            Ascension.sync(sp);
            sp.displayClientMessage(Component.translatable("message.dusklegion.tome_read", spent).withStyle(ChatFormatting.GOLD), false);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 0.6F, 0.7F);
            if (!sp.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.dusklegion.tome_of_unmaking.desc").withStyle(ChatFormatting.GRAY));
    }
}
