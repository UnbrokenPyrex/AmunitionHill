package com.tacztycoon.item;

import com.tacztycoon.registry.ModItems;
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
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

import javax.annotation.Nullable;
import java.util.List;

/**
 * The Tycoon Tablet: your money, income graphs, every machine and turret you own (with what is wrong with it) and
 * your delivery orders, from anywhere. Carrying one also warns you when a machine stops or a turret runs dry.
 */
public class TycoonTabletItem extends Item {
    public TycoonTabletItem(Properties props) {
        super(props);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        if (level.isClientSide) {
            DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> com.tacztycoon.client.screen.TabletScreen::open);
        }
        return InteractionResultHolder.sidedSuccess(player.getItemInHand(hand), level.isClientSide);
    }

    public static boolean alertsOn(ItemStack stack) {
        return !stack.hasTag() || !stack.getTag().getBoolean("AlertsOff");
    }

    /** The first tablet the player carries (hands first), or EMPTY. */
    public static ItemStack find(Player player) {
        for (InteractionHand hand : InteractionHand.values()) {
            if (player.getItemInHand(hand).is(ModItems.TYCOON_TABLET.get())) {
                return player.getItemInHand(hand);
            }
        }
        for (ItemStack s : player.getInventory().items) {
            if (s.is(ModItems.TYCOON_TABLET.get())) {
                return s;
            }
        }
        return ItemStack.EMPTY;
    }

    public static boolean has(Player player) {
        return !find(player).isEmpty();
    }

    /** Does the player carry a tablet with alerts on? */
    public static boolean wantsAlerts(Player player) {
        ItemStack t = find(player);
        return !t.isEmpty() && alertsOn(t);
    }

    public static void toggleAlerts(ServerPlayer player) {
        ItemStack t = find(player);
        if (t.isEmpty()) {
            return;
        }
        boolean on = !alertsOn(t);
        t.getOrCreateTag().putBoolean("AlertsOff", !on);
        player.displayClientMessage(Component.translatable(on ? "message.tacztycoon.tablet_alerts_on" : "message.tacztycoon.tablet_alerts_off")
                .withStyle(on ? ChatFormatting.GREEN : ChatFormatting.YELLOW), true);
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable("item.tacztycoon.tycoon_tablet.desc").withStyle(ChatFormatting.GRAY));
        lines.add(Component.translatable(alertsOn(stack) ? "item.tacztycoon.tycoon_tablet.alerts_on" : "item.tacztycoon.tycoon_tablet.alerts_off")
                .withStyle(ChatFormatting.DARK_GRAY));
    }
}
