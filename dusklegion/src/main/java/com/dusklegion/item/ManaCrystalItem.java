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
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

import javax.annotation.Nullable;
import java.util.List;

/**
 * A mana crystal, mined from the clusters that grow in the gates. Crush one in your hand for a little Umbra; it burns
 * long in a furnace or a Tycoon generator; and it goes into runes, elixirs, crystal blades and Tycoon gear.
 */
public class ManaCrystalItem extends net.minecraft.world.item.Item {
    public ManaCrystalItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (player instanceof ServerPlayer sp) {
            Profile p = DuskData.profile(sp.server, sp.getUUID());
            if (p.umbra >= p.maxUmbra()) {
                return InteractionResultHolder.pass(stack);
            }
            p.umbra = Math.min(p.maxUmbra(), p.umbra + 6.0F);
            Ascension.sync(sp);
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.AMETHYST_CLUSTER_BREAK, SoundSource.PLAYERS, 0.7F, 1.5F);
            if (!sp.getAbilities().instabuild) {
                stack.shrink(1);
            }
            sp.getCooldowns().addCooldown(this, 10);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public int getBurnTime(ItemStack stack, @Nullable RecipeType<?> type) {
        return 2400;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
        tip.add(Component.translatable("item.dusklegion.mana_crystal.desc").withStyle(ChatFormatting.GRAY));
    }

    /** The block forms of the crystal, with a line of their own. */
    public static class Placed extends BlockItem {
        private final String desc;

        public Placed(Block block, Properties props, String desc) {
            super(block, props);
            this.desc = desc;
        }

        @Override
        public int getBurnTime(ItemStack stack, @Nullable RecipeType<?> type) {
            return desc.endsWith("block.desc") ? 24000 : 0;
        }

        @Override
        public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tip, TooltipFlag flag) {
            tip.add(Component.translatable(desc).withStyle(ChatFormatting.GRAY));
        }
    }
}
