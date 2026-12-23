package com.dusklegion.item;

import com.dusklegion.DuskLegion;
import com.dusklegion.gate.Dungeon;
import com.dusklegion.gate.Gates;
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
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A Return Shard: hold it up for two and a half seconds inside a gate and it pulls you back out beside the gate. Taking a
 * hit breaks the pull. The way out of a fight that has gone wrong (in a hardcore world, the only one).
 */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID)
public class ReturnShardItem extends Item {
    public static final int CHANNEL = 50;

    public ReturnShardItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp && Gates.dungeonAt(sp) == null) {
            sp.displayClientMessage(Component.translatable("message.dusklegion.shard_nowhere"), true);
            return InteractionResultHolder.fail(stack);
        }
        player.startUsingItem(hand);
        if (!level.isClientSide) {
            level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PORTAL_TRIGGER, SoundSource.PLAYERS, 0.4F, 1.6F);
        }
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        if (level instanceof ServerLevel sl && left % 3 == 0) {
            double a = left * 0.6D;
            sl.sendParticles(ParticleTypes.REVERSE_PORTAL, user.getX() + Math.cos(a) * 0.8D, user.getY() + 0.2D + (CHANNEL - left) * 0.035D,
                    user.getZ() + Math.sin(a) * 0.8D, 3, 0.05D, 0.05D, 0.05D, 0.0D);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer sp) {
            Dungeon d = Gates.dungeonAt(sp);
            if (d != null) {
                Gates.leave(sp, d);
                sp.displayClientMessage(Component.translatable("message.dusklegion.shard_used").withStyle(ChatFormatting.AQUA), true);
                DuskLegion.LOGGER.info("Dusk Legion: {} uses a Return Shard out of gate #{}", sp.getScoreboardName(), d.id);
                if (!sp.getAbilities().instabuild) {
                    stack.shrink(1);
                }
            }
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return CHANNEL;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.dusklegion.return_shard.tip").withStyle(ChatFormatting.GRAY));
    }

    /** A blow breaks the pull. */
    @SubscribeEvent
    public static void onHurt(LivingHurtEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.isUsingItem() && sp.getUseItem().getItem() instanceof ReturnShardItem
                && event.getAmount() > 0.0F) {
            sp.stopUsingItem();
            sp.displayClientMessage(Component.translatable("message.dusklegion.shard_broken").withStyle(ChatFormatting.RED), true);
        }
    }
}
