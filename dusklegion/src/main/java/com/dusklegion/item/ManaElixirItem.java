package com.dusklegion.item;

import com.dusklegion.data.DuskData;
import com.dusklegion.data.Profile;
import com.dusklegion.progress.Ascension;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** Mana crystals and a stone, dissolved: it fills your Umbra, mends you and steadies you for a few seconds. */
public class ManaElixirItem extends net.minecraft.world.item.Item {
    public ManaElixirItem(Properties props) {
        super(props);
    }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level level, Player player, net.minecraft.world.InteractionHand hand) {
        return ItemUtils.startUsingInstantly(level, player, hand);
    }

    @Override
    public ItemStack finishUsingItem(ItemStack stack, Level level, LivingEntity user) {
        if (user instanceof ServerPlayer sp) {
            Profile p = DuskData.profile(sp.server, sp.getUUID());
            p.umbra = p.maxUmbra();
            Ascension.sync(sp);
            sp.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
            sp.addEffect(new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 120, 0));
            // the legion drinks with its caller: every shadow out within 24 blocks is mended and steadied too
            int shared = 0;
            for (com.dusklegion.data.LegionRecord r : p.legion) {
                if (!r.deployed || r.entity == null) {
                    continue;
                }
                if (com.dusklegion.shadow.Shadows.find(sp.server, r.entity) instanceof LivingEntity sh && sh.isAlive()
                        && sh.level() == sp.level() && sh.distanceToSqr(sp) < 24.0D * 24.0D) {
                    sh.heal(sh.getMaxHealth() * 0.25F);
                    sh.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 200, 1));
                    ((net.minecraft.server.level.ServerLevel) level).sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD,
                            sh.getX(), sh.getY() + sh.getBbHeight() * 0.6D, sh.getZ(), 8, 0.3D, 0.4D, 0.3D, 0.02D);
                    shared++;
                }
            }
            if (shared > 0) {
                sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dusklegion.elixir_shared", shared)
                        .withStyle(st -> st.withColor(0x9FD8FF)), true);
            }
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 1.0F, 1.2F);
            if (!sp.getAbilities().instabuild) {
                stack.shrink(1);
                if (stack.isEmpty()) {
                    return new ItemStack(Items.GLASS_BOTTLE);
                }
                sp.getInventory().add(new ItemStack(Items.GLASS_BOTTLE));
            }
        }
        return stack;
    }

    @Override
    public int getUseDuration(ItemStack stack) {
        return 28;
    }

    @Override
    public UseAnim getUseAnimation(ItemStack stack) {
        return UseAnim.DRINK;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.dusklegion.mana_elixir.desc").withStyle(ChatFormatting.GRAY));
    }
}
