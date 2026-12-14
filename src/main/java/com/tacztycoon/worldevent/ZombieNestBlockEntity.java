package com.tacztycoon.worldevent;

import com.tacztycoon.entity.enemy.EnemyKind;
import com.tacztycoon.entity.enemy.TycoonEnemy;
import com.tacztycoon.registry.ModBlockEntities;
import com.tacztycoon.registry.ModEntities;
import com.tacztycoon.wave.WaveManager;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class ZombieNestBlockEntity extends BlockEntity {
    private UUID eventId;
    private final List<UUID> spawned = new ArrayList<>();
    private int cooldown = 60;
    private int total;
    private boolean claimed;

    public ZombieNestBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntities.ZOMBIE_NEST.get(), pos, state);
    }

    public void setEvent(UUID id) {
        eventId = id;
        setChanged();
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, ZombieNestBlockEntity be) {
        if (!(level instanceof ServerLevel sl) || (level.getGameTime() + pos.asLong()) % 20 != 0) {
            return;
        }
        be.spawned.removeIf(u -> {
            Entity e = sl.getEntity(u);
            return e == null || !e.isAlive();
        });
        Player near = level.getNearestPlayer(pos.getX() + 0.5D, pos.getY(), pos.getZ() + 0.5D, 40.0D,
                p -> p.isAlive() && !p.isSpectator() && !((Player) p).isCreative());
        if (near == null) {
            return;
        }
        long day = level.getDayTime() / 24000L;
        int cap = (int) Math.min(8, 3 + day / 10);
        if (be.spawned.size() >= cap || (be.cooldown -= 20) > 0) {
            return;
        }
        be.cooldown = 160 + level.random.nextInt(100);
        int n = 1 + (day >= 15 && level.random.nextInt(3) == 0 ? 1 : 0);
        for (int i = 0; i < n; i++) {
            be.spawnOne(sl, near, day);
        }
        be.setChanged();
    }

    private void spawnOne(ServerLevel level, Player near, long day) {
        BlockPos at = WaveManager.findSpot(level, worldPosition, level.random, 2, 6);
        if (at == null) {
            return;
        }
        int r = level.random.nextInt(100);
        EnemyKind kind = r < 55 ? EnemyKind.GUNNER : r < 85 || day < 12 ? EnemyKind.SOLDIER
                : r < 95 || day < 20 ? EnemyKind.SHOCK_TROOPER : EnemyKind.JUGGERNAUT;
        TycoonEnemy mob = ModEntities.enemy(kind).create(level);
        if (mob == null) {
            return;
        }
        mob.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
        if (!level.noCollision(mob)) {
            return;
        }
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.EVENT, null, null);
        mob.setPersistenceRequired();
        mob.setTarget(near);
        if (level.tryAddFreshEntityWithPassengers(mob)) {
            spawned.add(mob.getUUID());
            total++;
            level.sendParticles(ParticleTypes.SCULK_SOUL, mob.getX(), mob.getY() + 0.5D, mob.getZ(), 12, 0.3D, 0.6D, 0.3D, 0.05D);
            level.playSound(null, at, SoundEvents.ZOMBIE_INFECT, SoundSource.HOSTILE, 1.0F, 0.7F);
        }
    }

    public void destroyedBy(ServerPlayer player) {
        if (!claimed && eventId != null) {
            claimed = true;
            WorldEventManager.nestDestroyed(player.server, eventId, player, worldPosition);
        }
    }

    /** Removed for any reason (a player, an explosion, the event ending). */
    public void gone(ServerLevel level) {
        level.sendParticles(ParticleTypes.SCULK_SOUL, worldPosition.getX() + 0.5D, worldPosition.getY() + 0.5D, worldPosition.getZ() + 0.5D,
                30, 0.5D, 0.5D, 0.5D, 0.08D);
        if (!claimed && eventId != null) {
            claimed = true;
            WorldEventManager.nestDestroyed(level.getServer(), eventId, null, worldPosition);
        }
    }

    public int total() {
        return total;
    }

    @Override
    protected void saveAdditional(CompoundTag tag) {
        super.saveAdditional(tag);
        if (eventId != null) {
            tag.putUUID("Event", eventId);
        }
        ListTag list = new ListTag();
        for (UUID u : spawned) {
            list.add(NbtUtils.createUUID(u));
        }
        tag.put("Spawned", list);
        tag.putInt("Total", total);
        tag.putBoolean("Claimed", claimed);
    }

    @Override
    public void load(CompoundTag tag) {
        super.load(tag);
        eventId = tag.hasUUID("Event") ? tag.getUUID("Event") : null;
        spawned.clear();
        for (Tag t : tag.getList("Spawned", Tag.TAG_INT_ARRAY)) {
            spawned.add(NbtUtils.loadUUID(t));
        }
        total = tag.getInt("Total");
        claimed = tag.getBoolean("Claimed");
    }
}
