package com.tacztycoon.finale;

import com.tacztycoon.advancement.TycoonTrigger;
import net.minecraft.ChatFormatting;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/**
 * Field intel the armed undead carry. Reading one (use) tells the next part of the story (intel.tacztycoon.N in the lang
 * file) to that player; eight of them make the Evac Codes.
 */
public class IntelItem extends com.tacztycoon.item.TycoonItem {
    public IntelItem(Properties properties) {
        super(properties, 0, true);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!level.isClientSide && player instanceof ServerPlayer sp) {
            CompoundTag data = sp.getPersistentData();
            int read = data.getInt("tacztycoon_intel_read");
            int total = 0;
            while (total < 100 && Language.getInstance().has("intel.tacztycoon." + total)) {
                total++;
            }
            if (total == 0) {
                total = 12; // the server has no lang file loaded: assume the default story length
            }
            int page = read % total;
            data.putInt("tacztycoon_intel_read", read + 1);
            sp.sendSystemMessage(Component.translatable("intel.tacztycoon.header", page + 1, total).withStyle(ChatFormatting.DARK_AQUA));
            sp.sendSystemMessage(Component.translatable("intel.tacztycoon." + page).withStyle(ChatFormatting.GRAY, ChatFormatting.ITALIC));
            level.playSound(null, sp.getX(), sp.getY(), sp.getZ(), SoundEvents.BOOK_PAGE_TURN, SoundSource.PLAYERS, 1.0F, 1.0F);
            TycoonTrigger.fire(sp, "intel", read + 1);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        super.appendHoverText(stack, level, tooltip, flag);
        tooltip.add(Component.translatable("item.tacztycoon.intel_dossier.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
