package com.tacztycoon.vehicle;

import com.tacztycoon.registry.ModEntities;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.List;

/** A packed-up vehicle: use it on the ground to deploy it. Sneak-use an empty hand on the vehicle to pack it again. */
public class VehicleKitItem extends Item {
    private final VehicleType type;

    public VehicleKitItem(Properties props, VehicleType type) {
        super(props.stacksTo(1));
        this.type = type;
    }

    public VehicleType vehicle() {
        return type;
    }

    @Override
    public InteractionResult useOn(UseOnContext ctx) {
        Level level = ctx.getLevel();
        if (level.isClientSide) {
            return InteractionResult.SUCCESS;
        }
        BlockPos pos = ctx.getClickedPos().relative(ctx.getClickedFace());
        VehicleEntity v = ModEntities.vehicle(type).create(level);
        if (v == null) {
            return InteractionResult.FAIL;
        }
        Player player = ctx.getPlayer();
        float yaw = player != null ? player.getYRot() : 0.0F;
        v.moveTo(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, yaw, 0.0F);
        if (!level.noCollision(v, v.getBoundingBox().deflate(0.05D))) {
            if (player != null) {
                player.displayClientMessage(Component.translatable("message.tacztycoon.vehicle_no_room").withStyle(ChatFormatting.RED), true);
            }
            return InteractionResult.FAIL;
        }
        CompoundTag state = ctx.getItemInHand().getTagElement("Vehicle");
        if (state != null) {
            v.loadState(state);
        } else {
            v.setHealth(type.maxHealth);
            v.setFuel(Math.min(type.fuelCapacity, VehicleEntity.FUEL_PER_ITEM));
        }
        if (player != null) {
            v.setOwner(player.getUUID());
        }
        level.addFreshEntity(v);
        ((ServerLevel) level).playSound(null, v.getX(), v.getY(), v.getZ(), SoundEvents.ARMOR_EQUIP_NETHERITE, SoundSource.PLAYERS, 1.0F, 0.6F);
        if (player == null || !player.getAbilities().instabuild) {
            ctx.getItemInHand().shrink(1);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void appendHoverText(ItemStack stack, @Nullable Level level, List<Component> lines, TooltipFlag flag) {
        lines.add(Component.translatable(getDescriptionId() + ".desc").withStyle(ChatFormatting.GRAY));
        CompoundTag state = stack.getTagElement("Vehicle");
        if (state != null) {
            lines.add(Component.translatable("tooltip.tacztycoon.vehicle_state", Math.round(state.getFloat("Health")),
                    Math.round(type.maxHealth), state.getInt("Fuel"), type.fuelCapacity).withStyle(ChatFormatting.GRAY));
        }
        lines.add(Component.translatable("tooltip.tacztycoon.vehicle_deploy").withStyle(ChatFormatting.DARK_GRAY));
    }
}
