package com.dusklegion.item;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** A Hunter's Draught: four hearts back at once, more over the next few seconds, and a little shield. */
public class HunterDraughtItem extends Item {
    public HunterDraughtItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (!level.isClientSide) {
            user.heal(8.0F);
            user.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 0));
            user.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, 0));
        }
        user.playSound(SoundEvents.GENERIC_DRINK, 1.0F, 1.0F);
        if (user instanceof Player p && p.getAbilities().instabuild) {
            return stack;
        }
        stack.shrink(1);
        if (user instanceof ServerPlayer sp) {
            ItemStack bottle = new ItemStack(Items.GLASS_BOTTLE);
            if (stack.isEmpty()) {
                return bottle;
            }
            if (!sp.getInventory().add(bottle)) {
                sp.drop(bottle, false);
            }
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 24;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.dusklegion.hunter_draught.tip").withStyle(ChatFormatting.GRAY));
    }
}
