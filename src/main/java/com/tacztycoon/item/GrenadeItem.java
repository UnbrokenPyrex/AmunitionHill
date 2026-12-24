package com.tacztycoon.item;

import com.tacztycoon.entity.GrenadeEntity;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;
import java.util.Locale;

/** A hand grenade. Right-click to throw; it bounces and goes off when the fuse runs out. */
public class GrenadeItem extends Item {
    public enum Kind {
        FRAG(50), INCENDIARY(45), SMOKE(30), FLASHBANG(35), CRYO(45), SHOCK(40),
        /** Dusk Legion's mana crystals packed round a charge: a burst of raw mana (needs Dusk Legion to be made). */
        MANA(40),
        /** Fire support markers: they pop coloured smoke and call in what they are for. */
        AIRSTRIKE(40), ARTILLERY(40), SUPPLY(40);

        public final int fuse;

        Kind(int fuse) {
            this.fuse = fuse;
        }

        public String id() {
            return name().toLowerCase(Locale.ROOT);
        }

        public boolean isMarker() {
            return this == AIRSTRIKE || this == ARTILLERY || this == SUPPLY;
        }

        /** The item id, for the description key. */
        public String itemId() {
            return switch (this) {
                case FLASHBANG -> "flashbang";
                case AIRSTRIKE -> "airstrike_marker";
                case ARTILLERY -> "artillery_marker";
                case SUPPLY -> "supply_flare";
                default -> id() + "_grenade";
            };
        }
    }

    private final Kind kind;

    public GrenadeItem(Properties properties, Kind kind) {
        super(properties);
        this.kind = kind;
    }

    public Kind kind() {
        return kind;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (kind.isMarker() && !level.isClientSide
                && !com.tacztycoon.support.FireSupport.mayCall((net.minecraft.server.level.ServerPlayer) player, kind)) {
            return InteractionResultHolder.fail(stack);
        }
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SNOWBALL_THROW, SoundSource.PLAYERS,
                0.6F, 0.4F / (level.getRandom().nextFloat() * 0.4F + 0.8F));
        if (!level.isClientSide) {
            GrenadeEntity grenade = new GrenadeEntity(level, player);
            grenade.setItem(stack.copyWithCount(1));
            grenade.shootFromRotation(player, player.getXRot(), player.getYRot(), -4.0F, player.isShiftKeyDown() ? 0.55F : 1.05F, 1.0F);
            level.addFreshEntity(grenade);
        }
        player.getCooldowns().addCooldown(this, kind == Kind.SUPPLY ? 20 * 30 : 15);
        player.awardStat(Stats.ITEM_USED.get(this));
        if (!player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide());
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable("item.tacztycoon." + kind.itemId() + ".desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("tooltip.tacztycoon.grenade_throw", String.format(Locale.ROOT, "%.1f", kind.fuse / 20.0F))
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
