package com.dusklegion.item;

import com.dusklegion.data.DuskData;
import com.dusklegion.data.Profile;
import com.dusklegion.gate.GateTier;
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
 * A mana stone, ranked E to S: what is left of a gate's dead when they fall (the S-rank only from the masters of Black
 * gates). Hold use to draw its mana into yourself (Umbra and experience), or keep it: the Tycoon market buys them,
 * traders order them, and they go into runes, elixirs, crystal blades and Tycoon gear.
 */
public class ManaCoreItem extends Item {
    /** E, D, C, B, A, S. */
    public static final String[] RANKS = {"E", "D", "C", "B", "A", "S"};
    private static final long[] XP = {12, 40, 110, 300, 800, 3000};
    private static final float[] UMBRA = {8, 16, 28, 45, 70, 200};
    /** Kills' worth toward a shadow's next rank, when it is fed to one. */
    private static final int[] SHADOW = {2, 5, 12, 25, 50, 150};

    /** Its gate's rank (null for the S-rank stone). */
    @Nullable
    public final GateTier tier;
    /** 0 E ... 5 S. */
    public final int rank;

    public ManaCoreItem(@Nullable GateTier tier, int rank, Properties props) {
        super(props);
        this.tier = tier;
        this.rank = rank;
    }

    /** Kills' worth to a shadow fed this stone. */
    public int shadowWorth() {
        return SHADOW[rank];
    }

    public ManaCoreItem(GateTier tier, Properties props) {
        this(tier, tier.ordinal(), props);
    }

    @Override
    public boolean isFoil(ItemStack stack) {
        return this.rank >= 3;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        player.startUsingItem(hand);
        return InteractionResultHolder.consume(player.getItemInHand(hand));
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 20 + rank * 6;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.BOW;
    }

    @Override
    public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        if (level instanceof ServerLevel sl && left % 3 == 0) {
            sl.sendParticles(rank >= 5 ? ParticleTypes.END_ROD : ParticleTypes.ENCHANT, user.getX(), user.getY() + 1.0D, user.getZ(), 4,
                    0.4D, 0.5D, 0.4D, 0.4D);
        }
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer sp) {
            Profile p = DuskData.profile(sp.server, sp.getUUID());
            p.umbra = Math.min(p.maxUmbra(), p.umbra + UMBRA[rank]);
            Ascension.giveXp(sp, XP[rank]);
            Ascension.sync(sp);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.4F - rank * 0.12F);
            ((ServerLevel) level).sendParticles(ParticleTypes.FLASH, sp.getX(), sp.getY() + 1.0D, sp.getZ(), 1, 0, 0, 0, 0);
            sp.displayClientMessage(Component.translatable("message.dusklegion.stone_absorbed", RANKS[rank], XP[rank], (int) UMBRA[rank])
                    .withStyle(st -> st.withColor(0x9AE6FF)), true);
            if (!sp.getAbilities().instabuild) {
                stack.shrink(1);
            }
            com.dusklegion.progress.DailyQuest.count(sp, com.dusklegion.progress.QuestDef.Kind.ABSORB, null, 1);
        }
        return stack;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        if (tier != null) {
            tip.add(Component.translatable("item.dusklegion.mana_core.tip", Component.translatable("gate.dusklegion." + this.tier.id))
                    .withStyle(ChatFormatting.GRAY));
        } else {
            tip.add(Component.translatable("item.dusklegion.sovereign_core.tip").withStyle(ChatFormatting.GOLD));
        }
        tip.add(Component.translatable("item.dusklegion.mana_core.use").withStyle(ChatFormatting.DARK_GRAY));
        tip.add(Component.translatable("item.dusklegion.mana_core.feed", SHADOW[rank]).withStyle(ChatFormatting.DARK_AQUA));
    }
}
