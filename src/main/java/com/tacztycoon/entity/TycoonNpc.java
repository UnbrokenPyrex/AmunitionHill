package com.tacztycoon.entity;

import com.tacztycoon.config.TycoonConfig;
import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.FloatGoal;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

import javax.annotation.Nullable;
import java.util.UUID;

/**
 * Stationary, invulnerable trader NPC. Right-click to trade; the owner can sneak + right-click with an
 * empty hand to pack the NPC back into its contract.
 */
public abstract class TycoonNpc extends PathfinderMob {
    @Nullable
    private UUID owner;
    private String ownerName = "";

    protected TycoonNpc(EntityType<? extends TycoonNpc> type, Level level) {
        super(type, level);
        this.setPersistenceRequired();
    }

    public static AttributeSupplier.Builder createAttributes() {
        return Mob.createMobAttributes()
                .add(Attributes.MAX_HEALTH, 20.0D)
                .add(Attributes.MOVEMENT_SPEED, 0.0D)
                .add(Attributes.KNOCKBACK_RESISTANCE, 1.0D);
    }

    @Override
    protected void registerGoals() {
        this.goalSelector.addGoal(0, new FloatGoal(this));
        this.goalSelector.addGoal(1, new LookAtPlayerGoal(this, Player.class, 8.0F, 1.0F));
        this.goalSelector.addGoal(2, new RandomLookAroundGoal(this));
    }

    /** Opens this NPC's trading screen. Server side only. */
    protected abstract void openFor(ServerPlayer player);

    /** Contract item returned when the NPC is packed up. */
    protected abstract ItemStack contractItem();

    @Override
    protected InteractionResult mobInteract(Player player, InteractionHand hand) {
        if (hand != InteractionHand.MAIN_HAND) {
            return InteractionResult.PASS;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.is(Items.NAME_TAG)) {
            return InteractionResult.PASS; // let the name tag rename the NPC
        }
        if (!this.level().isClientSide && player instanceof ServerPlayer serverPlayer) {
            if (player.isShiftKeyDown() && held.isEmpty()) {
                tryPackUp(serverPlayer);
            } else {
                openFor(serverPlayer);
            }
        }
        return InteractionResult.sidedSuccess(this.level().isClientSide);
    }

    private void tryPackUp(ServerPlayer player) {
        if (!canManage(player)) {
            player.displayClientMessage(Component.translatable("message.tacztycoon.not_owner",
                    ownerName.isEmpty() ? "an admin" : ownerName).withStyle(ChatFormatting.RED), true);
            return;
        }
        ItemStack contract = contractItem();
        if (this.hasCustomName()) {
            contract.setHoverName(this.getCustomName());
        }
        if (!player.getInventory().add(contract) && !contract.isEmpty()) {
            player.drop(contract, false);
        }
        player.displayClientMessage(Component.translatable("message.tacztycoon.packed_up", this.getDisplayName()), true);
        this.playSound(SoundEvents.ITEM_PICKUP, 0.8F, 1.0F);
        this.discard();
    }

    public boolean canManage(Player player) {
        if (player.getAbilities().instabuild) {
            return true;
        }
        if (owner != null && owner.equals(player.getUUID())) {
            return true;
        }
        return owner != null && !TycoonConfig.COMMON.onlyOwnerCanPackUp.get();
    }

    public void setOwner(UUID owner, String name) {
        this.owner = owner;
        this.ownerName = name == null ? "" : name;
    }

    @Nullable
    public UUID getOwner() {
        return owner;
    }

    public String getOwnerName() {
        return ownerName;
    }

    // ------------------------------------------------------------------ behaviour tweaks

    @Override
    public boolean removeWhenFarAway(double distanceToClosestPlayer) {
        return false;
    }

    @Override
    public boolean shouldShowName() {
        return true;
    }

    @Override
    public boolean isPushable() {
        return false;
    }

    @Override
    protected void doPush(Entity entity) {
    }

    @Override
    protected void pushEntities() {
    }

    @Override
    public boolean canBeLeashed(Player player) {
        return false;
    }

    @Override
    public boolean isInvulnerableTo(DamageSource source) {
        if (source.is(DamageTypeTags.BYPASSES_INVULNERABILITY)) {
            return false; // /kill and the void still work
        }
        if (source.getEntity() instanceof Player player && player.getAbilities().instabuild) {
            return false; // creative players can remove NPCs
        }
        return true;
    }

    @Nullable
    @Override
    protected SoundEvent getAmbientSound() {
        return null;
    }

    @Override
    public int getAmbientSoundInterval() {
        return 400;
    }

    @Override
    public void addAdditionalSaveData(CompoundTag tag) {
        super.addAdditionalSaveData(tag);
        if (owner != null) {
            tag.putUUID("TycoonOwner", owner);
        }
        tag.putString("TycoonOwnerName", ownerName);
    }

    @Override
    public void readAdditionalSaveData(CompoundTag tag) {
        super.readAdditionalSaveData(tag);
        if (tag.hasUUID("TycoonOwner")) {
            owner = tag.getUUID("TycoonOwner");
        }
        ownerName = tag.getString("TycoonOwnerName");
    }
}
