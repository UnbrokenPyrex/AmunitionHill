package com.tacztycoon.item;

import com.tacztycoon.entity.TycoonNpc;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gameevent.GameEvent;
import javax.annotation.Nullable;

import java.util.List;
import java.util.function.Supplier;

/** Right-click a block to hire (spawn) a Tycoon NPC that belongs to you. */
public class NpcContractItem extends Item {
    private final Supplier<? extends EntityType<? extends TycoonNpc>> type;

    public NpcContractItem(Properties properties, Supplier<? extends EntityType<? extends TycoonNpc>> type) {
        super(properties);
        this.type = type;
    }

    @Override
    public InteractionResult useOn(UseOnContext context) {
        Level level = context.getLevel();
        if (!(level instanceof ServerLevel serverLevel)) {
            return InteractionResult.SUCCESS;
        }
        Player player = context.getPlayer();
        BlockPos clicked = context.getClickedPos();
        BlockPos pos = level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty()
                ? clicked
                : clicked.relative(context.getClickedFace());

        TycoonNpc npc = type.get().create(serverLevel);
        if (npc == null) {
            return InteractionResult.FAIL;
        }
        float yaw = player != null ? Mth.wrapDegrees(player.getYRot() + 180.0F) : 0.0F;
        npc.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, yaw, 0.0F);
        npc.setYHeadRot(yaw);
        npc.setYBodyRot(yaw);
        if (!serverLevel.noCollision(npc)) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.tacztycoon.no_room").withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.FAIL;
        }

        ItemStack stack = context.getItemInHand();
        if (player != null) {
            npc.setOwner(player.getUUID(), player.getGameProfile().getName());
        }
        if (stack.hasCustomHoverName()) {
            npc.setCustomName(stack.getHoverName());
        }
        serverLevel.addFreshEntity(npc);
        level.playSound(null, pos, SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0F, 1.0F);
        level.gameEvent(player, GameEvent.ENTITY_PLACE, pos);
        if (player == null || !player.getAbilities().instabuild) {
            stack.shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        super.appendHoverText(stack, level, tooltip, flag);
    }
}
