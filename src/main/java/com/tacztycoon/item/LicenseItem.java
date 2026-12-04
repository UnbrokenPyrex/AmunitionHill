package com.tacztycoon.item;

import com.tacztycoon.advancement.TycoonTrigger;
import com.tacztycoon.economy.Bank;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.registry.ModSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** A business license: right-click to register it on your account for a permanent perk. */
public class LicenseItem extends Item {
    private final String perk;
    private final int level;

    public LicenseItem(Properties properties, String perk, int level) {
        super(properties);
        this.perk = perk;
        this.level = level;
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level world, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (world.isClientSide || !(player instanceof ServerPlayer sp)) {
            return InteractionResultHolder.sidedSuccess(stack, world.isClientSide);
        }
        Bank bank = Bank.get(sp.server);
        int have = bank.perk(sp.getUUID(), perk);
        if (have >= level) {
            sp.displayClientMessage(Component.translatable("message.tacztycoon.license_have").withStyle(ChatFormatting.YELLOW), true);
            return InteractionResultHolder.fail(stack);
        }
        if (have < level - 1) {
            sp.displayClientMessage(Component.translatable("message.tacztycoon.license_previous").withStyle(ChatFormatting.RED), true);
            return InteractionResultHolder.fail(stack);
        }
        bank.setPerk(sp.getUUID(), perk, level);
        if (!sp.getAbilities().instabuild) {
            stack.shrink(1);
        }
        sp.sendSystemMessage(Component.translatable("message.tacztycoon.license_used", getDescription(),
                Component.translatable(getDescriptionId() + ".desc")).withStyle(ChatFormatting.GREEN));
        world.playSound(null, sp.blockPosition(), ModSounds.ORDER_COMPLETE.get(), SoundSource.PLAYERS, 0.8F, 1.2F);
        int total = bank.account(sp.getUUID()).perks.values().stream().mapToInt(Integer::intValue).sum();
        TycoonTrigger.fire(sp, "license", total);
        EconomyService.sync(sp);
        return InteractionResultHolder.consume(stack);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        tooltip.add(Component.translatable("item.tacztycoon.license.use").withStyle(ChatFormatting.DARK_GRAY));
    }
}
