package com.dusklegion.shadow;

import com.dusklegion.DuskLegion;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.LegionRecord;
import com.dusklegion.data.Profile;
import com.dusklegion.data.Stat;
import com.dusklegion.echo.EchoEntity;
import com.dusklegion.echo.Echoes;
import com.dusklegion.network.ActionPacket;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.EventPacket;
import com.dusklegion.progress.Ascension;
import com.dusklegion.registry.DLParticles;
import com.dusklegion.registry.DLSounds;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.UUID;

/** A player's legion: binding an echo into it, and summoning, dismissing and releasing its shadows. */
public final class Legion {
    private static int logged;

    private Legion() {
    }

    /** How many shadows a player can keep in the legion (deployed or not). */
    public static int maxKept(Profile p) {
        return 8 + p.level / 2 + p.stat(Stat.DOMINION) / 2;
    }

    public static String nameFor(String type, String creature) {
        return creature;
    }

    /** A bound echo joins the legion, and rises at once if there is room in the field. */
    public static String bind(ServerPlayer player, EchoEntity echo) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        CompoundTag nbt = echo.snapshot == null ? new CompoundTag() : echo.snapshot;
        LegionRecord r = new LegionRecord(echo.typeId(), nbt, echo.displayName(), echo.maxHealth, echo.power());
        p.legion.add(r);
        Vec3 at = echo.position();
        echo.discard();
        com.dusklegion.progress.Awards.award(player, "first_shadow");
        if (echo.boss) {
            com.dusklegion.progress.Awards.award(player, "boss_bound");
        }
        net.minecraft.nbt.ListTag hands = nbt.getList("HandItems", net.minecraft.nbt.Tag.TAG_COMPOUND);
        if (!hands.isEmpty() && hands.getCompound(0).getString("id").startsWith("tacz:")) {
            com.dusklegion.progress.Awards.award(player, "armed_shadow");
        }
        if (p.deployedCount() < p.capacity()) {
            deploy(player.serverLevel(), player.getUUID(), r, at);
        } else {
            player.displayClientMessage(Component.translatable("message.dusklegion.bound_stored", r.name).withStyle(ChatFormatting.GRAY), true);
        }
        DuskData.dirty(player.server);
        Ascension.syncLegion(player);
        return r.name;
    }

    /** Raise a shadow from its record at a spot (a bound echo's place, or beside its caller). */
    @Nullable
    public static Mob deploy(ServerLevel level, UUID owner, LegionRecord r, Vec3 at) {
        EntityType<?> type = EntityType.byString(r.type).orElse(null);
        if (type == null) {
            return null;
        }
        Entity e = type.create(level);
        if (!(e instanceof Mob mob)) {
            if (e != null) {
                e.discard();
            }
            return null;
        }
        CompoundTag nbt = r.nbt.copy();
        float health = nbt.contains("Health") ? nbt.getFloat("Health") : -1.0F;
        try {
            mob.load(nbt);
        } catch (RuntimeException ex) {
            DuskLegion.LOGGER.warn("Dusk Legion: could not restore a {}: {}", r.type, ex.toString());
        }
        mob.setUUID(UUID.randomUUID());
        // a shadow rises facing its caller
        ServerPlayer facing = level.getServer().getPlayerList().getPlayer(owner);
        float yaw = facing != null && facing.level() == level
                ? (float) (Math.toDegrees(Math.atan2(facing.getZ() - at.z, facing.getX() - at.x)) - 90.0D)
                : level.random.nextFloat() * 360.0F;
        mob.moveTo(at.x, at.y, at.z, yaw, 0.0F);
        mob.setYHeadRot(yaw);
        mob.yHeadRotO = yaw;
        mob.setYBodyRot(yaw);
        mob.yBodyRotO = yaw;
        mob.setDeltaMovement(Vec3.ZERO);
        Shadows.tag(mob, owner, r.id, r.rank);
        mob.setHealth(health > 0.0F ? health : mob.getMaxHealth());
        mob.clearFire();
        r.deployed = true;
        r.entity = mob.getUUID();
        level.addFreshEntity(mob);
        // tell everyone close by at once (tracking does too, but a shadow should never show up undressed)
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(mob) < 160.0D * 160.0D) {
                DLNetwork.sendTo(sp, new com.dusklegion.network.ShadowInfoPacket(mob.getId(), true, sp.getUUID().equals(owner), r.rank));
            }
        }
        ServerPlayer caller = level.getServer().getPlayerList().getPlayer(owner);
        if (caller != null && DuskData.profile(level.getServer(), owner).deployedCount() >= 5) {
            com.dusklegion.progress.Awards.award(caller, "legion_five");
        }
        mob.setHealth(health > 0.0F ? Math.min(health, mob.getMaxHealth()) : mob.getMaxHealth());
        puff(mob, true);
        sound(level, at.x, at.y, at.z, DLSounds.SUMMON.get(), 0.9F + level.random.nextFloat() * 0.2F);
        if (logged++ < 12) {
            DuskLegion.LOGGER.info("Dusk Legion: a shadow {} rises at {}, {}, {}", r.type, Math.round(at.x), Math.round(at.y), Math.round(at.z));
        }
        return mob;
    }

    /** Put a deployed shadow back into the legion, keeping its state (and its wounds). */
    public static void stow(ServerLevel level, LegionRecord r, boolean stayDeployed) {
        if (r.entity != null) {
            Entity e = Shadows.find(level.getServer(), r.entity);
            if (e instanceof Mob mob && mob.isAlive()) {
                CompoundTag nbt = Echoes.snapshot(mob);
                nbt.putFloat("Health", mob.getHealth());
                nbt.remove("ForgeData");
                r.nbt = nbt;
                puff(mob, false);
                if (mob.level() instanceof ServerLevel sl) {
                    sound(sl, mob.getX(), mob.getY(), mob.getZ(), DLSounds.DISMISS.get(), 1.0F);
                }
                mob.discard();
            }
        }
        r.entity = null;
        r.deployed = stayDeployed;
    }

    /** A dark burst where a shadow comes or goes. */
    private static long soundTick = -1;
    private static int soundsThisTick;

    /** At most two summon / dismiss sounds a tick: calling out a whole legion should not be a wall of noise. */
    private static void sound(ServerLevel level, double x, double y, double z, net.minecraft.sounds.SoundEvent ev, float pitch) {
        long t = level.getGameTime();
        if (t != soundTick) {
            soundTick = t;
            soundsThisTick = 0;
        }
        if (soundsThisTick++ < 2) {
            level.playSound(null, x, y, z, ev, SoundSource.PLAYERS, 0.8F, pitch);
        }
    }

    public static void puff(Entity e, boolean arriving) {
        if (e.level() instanceof ServerLevel sl) {
            double h = e.getBbHeight();
            sl.sendParticles(DLParticles.ASH.get(), e.getX(), e.getY() + h * 0.5D, e.getZ(), 24 + (int) (h * 10), e.getBbWidth() * 0.4D,
                    h * 0.4D, e.getBbWidth() * 0.4D, 0.02D);
            sl.sendParticles(DLParticles.EMBER.get(), e.getX(), e.getY() + (arriving ? 0.1D : h * 0.5D), e.getZ(), arriving ? 30 : 16,
                    e.getBbWidth() * 0.4D, arriving ? 0.1D : h * 0.3D, e.getBbWidth() * 0.4D, arriving ? 0.09D : 0.05D);
            sl.sendParticles(ParticleTypes.SQUID_INK, e.getX(), e.getY() + 0.1D, e.getZ(), 10, e.getBbWidth() * 0.5D, 0.05D,
                    e.getBbWidth() * 0.5D, 0.02D);
        }
    }

    /** Summon a resting shadow beside its caller. */
    public static boolean summon(ServerPlayer player, LegionRecord r) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        long now = player.server.overworld().getGameTime();
        if (r.deployed) {
            return false;
        }
        if (r.restUntil > now) {
            DLNetwork.sendTo(player, new EventPacket(EventPacket.DENIED, 0, (int) (r.restUntil - now), 0.0F, "resting"));
            return false;
        }
        if (p.deployedCount() >= p.capacity()) {
            DLNetwork.sendTo(player, new EventPacket(EventPacket.DENIED, 0, 0, 0.0F, "capacity"));
            return false;
        }
        Vec3 at = spotNear(player, p.deployedCount());
        return deploy(player.serverLevel(), player.getUUID(), r, at) != null;
    }

    /** A spot in a ring round the caller, on the ground. */
    static Vec3 spotNear(ServerPlayer player, int i) {
        double a = i * 2.39996D + player.getYRot() * Math.PI / 180.0D;
        double r = 2.0D + (i % 3);
        BlockPos col = BlockPos.containing(player.getX() + Math.cos(a) * r, player.getY() + 1.0D, player.getZ() + Math.sin(a) * r);
        ServerLevel level = player.serverLevel();
        for (int dy = 0; dy > -4; dy--) {
            BlockPos p = col.above(dy);
            if (!level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()
                    && level.getBlockState(p).getCollisionShape(level, p).isEmpty()) {
                return Vec3.atBottomCenterOf(p);
            }
        }
        return player.position();
    }

    public static void summonAll(ServerPlayer player) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        for (LegionRecord r : new ArrayList<>(p.legion)) {
            if (p.deployedCount() >= p.capacity()) {
                break;
            }
            long now = player.server.overworld().getGameTime();
            if (!r.deployed && r.restUntil <= now) {
                summon(player, r);
            }
        }
    }

    public static void dismissAll(ServerPlayer player, boolean stayDeployed) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        for (LegionRecord r : p.legion) {
            if (r.deployed) {
                stow(player.serverLevel(), r, stayDeployed);
            }
        }
    }

    /** After a log-in, a respawn or a portal: bring back the shadows that were out. */
    public static void redeploy(ServerPlayer player) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        int i = 0;
        long now = player.server.overworld().getGameTime();
        for (LegionRecord r : p.legion) {
            if (r.deployed && r.entity == null) {
                r.deployed = false;
                if (i < p.capacity() && r.restUntil <= now) {
                    deploy(player.serverLevel(), player.getUUID(), r, spotNear(player, i++));
                }
            }
        }
        Ascension.sync(player);
        Ascension.syncLegion(player);
    }

    public static void action(ServerPlayer player, ActionPacket m) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        LegionRecord r = p.record(m.record());
        switch (m.action()) {
            case ActionPacket.SPEND -> {
                Stat[] all = Stat.values();
                if (m.stat() >= 0 && m.stat() < all.length) {
                    Ascension.spend(player, all[m.stat()]);
                }
                return;
            }
            case ActionPacket.SUMMON -> {
                if (r != null) {
                    summon(player, r);
                }
            }
            case ActionPacket.DISMISS -> {
                if (r != null && r.deployed) {
                    stow(player.serverLevel(), r, false);
                }
            }
            case ActionPacket.RELEASE -> {
                if (r != null) {
                    if (r.deployed) {
                        stow(player.serverLevel(), r, false);
                    }
                    p.legion.remove(r);
                    player.displayClientMessage(Component.translatable("message.dusklegion.released", r.name).withStyle(ChatFormatting.GRAY), true);
                }
            }
            case ActionPacket.SUMMON_ALL -> summonAll(player);
            case ActionPacket.DISMISS_ALL -> dismissAll(player, false);
            case ActionPacket.TOGGLE_ALL -> {
                if (p.deployedCount() > 0) {
                    dismissAll(player, false);
                } else {
                    summonAll(player);
                }
            }
            case ActionPacket.CAST -> {
                com.dusklegion.ability.Abilities.cast(player, m.stat());
                return;
            }
            case ActionPacket.EQUIP -> {
                com.dusklegion.ability.Abilities.equip(player, m.stat() & 3,
                        com.dusklegion.ability.Ability.byIndex((m.stat() >> 2) - 1));
                return;
            }
            case ActionPacket.OPEN -> {
            }
            default -> {
                return;
            }
        }
        DuskData.dirty(player.server);
        Ascension.sync(player);
        Ascension.syncLegion(player);
    }

    /** The record of a living shadow entity, if its caller's profile still has it. */
    @Nullable
    public static LegionRecord recordOf(Entity shadow) {
        Profile p = Shadows.profileOf(shadow);
        UUID id = Shadows.record(shadow);
        return p == null || id == null ? null : p.record(id);
    }

    public static float healthOf(LivingEntity e) {
        return e.getHealth();
    }
}
