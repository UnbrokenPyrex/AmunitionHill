package com.tacztycoon.item;

import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.wave.WaveManager;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Blow it to call a horde down on yourself (and anyone nearby): waves of armed undead, a Warlord, and the loot. */
public class WarHornItem extends Item {
    public WarHornItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (level.isClientSide || !(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (sp.isCreative() || sp.isSpectator()) {
            sp.displayClientMessage(Component.translatable("message.tacztycoon.war_horn_survival").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }
        if (WaveManager.waveOf(sp) != null) {
            sp.displayClientMessage(Component.translatable("message.tacztycoon.war_horn_busy").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }
        if (WaveManager.start(sp, TycoonConfig.COMMON.hordeWaves.get(), false) != null) {
            stack.shrink(1);
            sp.getCooldowns().addCooldown(this, 100);
            return InteractionResultHolder.consume(stack);
        }
        return InteractionResultHolder.fail(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.tacztycoon.war_horn.desc", TycoonConfig.COMMON.hordeWaves.get())
                .withStyle(ChatFormatting.GRAY));
    }
}
