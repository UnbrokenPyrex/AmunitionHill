package com.dusklegion.item;

import com.dusklegion.data.DuskData;
import com.dusklegion.data.Profile;
import com.dusklegion.progress.Ascension;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A rune stone cut from mana stones and crystals: break it and what was in it is yours. A Rune of Insight gives one free
 * stat point; a Rune of Ascension three, and fills your Umbra.
 */
public class RuneItem extends Item {
    private final int points;

    public RuneItem(int points, Properties props) {
        super(props);
        this.points = points;
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return points >= 3;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 32;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer sp) {
            Profile p = DuskData.profile(sp.server, sp.getUUID());
            p.points += points;
            if (points >= 3) {
                p.umbra = p.maxUmbra();
            }
            Ascension.sync(sp);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0F, 0.8F);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.AMETHYST_BLOCK_BREAK, SoundSource.PLAYERS, 1.0F, 0.7F);
            ((ServerLevel) level).sendParticles(ParticleTypes.TOTEM_OF_UNDYING, sp.getX(), sp.getY() + 1.0D, sp.getZ(), 30, 0.5D, 0.8D, 0.5D, 0.3D);
            sp.displayClientMessage(Component.translatable("message.dusklegion.rune_used", points).withStyle(st -> st.withColor(0xFFD866)), true);
            if (!sp.getAbilities().instabuild) {
                stack.shrink(1);
            }
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
    }
}
