package com.dusklegion.shadow;

import com.dusklegion.DuskLegion;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.LegionRecord;
import com.dusklegion.data.Profile;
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
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.UUID;

/**
 * A player's legion: binding an echo into it; summoning, dismissing and releasing its shadows; sinking them into the
 * caller's shadow and raising them again (beside the caller, or out of the ground behind a foe); stances; Arise.
 */
public final class Legion {
    private static int logged;

    private Legion() {
    }

    /** How many shadows a player can keep in the legion (deployed or not). */
    public static int maxKept(Profile p) {
        return 8 + p.level / 2 + p.stat(com.dusklegion.data.Stat.DOMINION) / 2;
    }

    public static String nameFor(String type, String creature) {
        return creature;
    }

    /** A bound echo joins the legion and rises at once; in the Lurk stance it sinks into its caller's shadow once things are quiet. */
    public static String bind(ServerPlayer player, EchoEntity echo) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        CompoundTag nbt = echo.snapshot == null ? new CompoundTag() : echo.snapshot;
        LegionRecord r = new LegionRecord(echo.typeId(), nbt, echo.displayName(), echo.maxHealth, echo.power());
        r.given = Names.fresh(p, player.getRandom());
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
        if (p.fieldCount() < p.capacity()) {
            deploy(player.serverLevel(), player.getUUID(), r, at, false);
        } else {
            player.displayClientMessage(Component.translatable("message.dusklegion.bound_stored", r.label()).withStyle(ChatFormatting.GRAY), true);
        }
        DuskData.dirty(player.server);
        Ascension.syncLegion(player);
        return r.label();
    }

    @Nullable
    public static Mob deploy(ServerLevel level, UUID owner, LegionRecord r, Vec3 at) {
        return deploy(level, owner, r, at, false);
    }

    /** Raise a shadow from its record at a spot (a bound echo's place, beside its caller, behind a foe). */
    @Nullable
    public static Mob deploy(ServerLevel level, UUID owner, LegionRecord r, Vec3 at, boolean quiet) {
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
        if (r.given == null || r.given.isEmpty()) {
            r.given = Names.fresh(DuskData.profile(level.getServer(), owner), level.random);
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
        // its calling: the one set for it, else the one its kind takes to
        Calling natural = Calling.natural(mob);
        Calling calling = r.calling >= 0 ? Calling.byIndex(r.calling) : natural;
        CompoundTag ctag = mob.getPersistentData().getCompound(Shadows.KEY);
        ctag.putInt("Natural", natural.ordinal());
        ctag.putInt("Calling", calling.ordinal());
        mob.setHealth(health > 0.0F ? health : mob.getMaxHealth());
        mob.clearFire();
        r.deployed = true;
        r.submerged = false;
        r.entity = mob.getUUID();
        level.addFreshEntity(mob);
        // tell everyone close by at once (tracking does too, but a shadow should never show up undressed)
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(mob) < 160.0D * 160.0D) {
                DLNetwork.sendTo(sp, new com.dusklegion.network.ShadowInfoPacket(mob.getId(), true, sp.getUUID().equals(owner), r.rank,
                        calling.ordinal()));
            }
        }
        ServerPlayer caller = level.getServer().getPlayerList().getPlayer(owner);
        if (caller != null && DuskData.profile(level.getServer(), owner).deployedCount() >= 5) {
            com.dusklegion.progress.Awards.award(caller, "legion_five");
        }
        mob.setHealth(health > 0.0F ? Math.min(health, mob.getMaxHealth()) : mob.getMaxHealth());
        puff(mob, true);
        if (!quiet) {
            sound(level, at.x, at.y, at.z, DLSounds.SUMMON.get(), 0.9F + level.random.nextFloat() * 0.2F);
        }
        if (logged++ < 16) {
            DuskLegion.LOGGER.info("Dusk Legion: a shadow {} rises at {}, {}, {}", r.type, Math.round(at.x), Math.round(at.y), Math.round(at.z));
        }
        return mob;
    }

    /** Put a deployed shadow back into the legion, keeping its state (and its wounds). */
    public static void stow(ServerLevel level, LegionRecord r, boolean stayDeployed) {
        UUID id = r.entity;
        r.entity = null;
        if (id != null) {
            Entity e = Shadows.find(level.getServer(), id);
            if (e instanceof Mob mob && mob.isAlive()) {
                save(r, mob);
                puff(mob, false);
                if (mob.level() instanceof ServerLevel sl) {
                    sound(sl, mob.getX(), mob.getY(), mob.getZ(), DLSounds.DISMISS.get(), 1.0F);
                }
                mob.ejectPassengers();
                mob.discard();
            }
        }
        r.deployed = stayDeployed;
        if (!stayDeployed) {
            r.submerged = false;
            r.tempUntil = 0L;
        }
    }

    /** Keep a living shadow's state (what it holds, its wounds) in its record now. */
    public static void stowState(Mob mob, LegionRecord r) {
        save(r, mob);
    }

    private static final java.util.Map<UUID, Boolean> HORDE = new java.util.HashMap<>();

    /** In a TaCZ Tycoon horde fight with a legion out: the legion stands firmer (a Challenge and a war-cry reach half as far again). */
    public static double hordeBoost(@Nullable ServerPlayer owner) {
        return owner != null && HORDE.getOrDefault(owner.getUUID(), false) ? 1.5D : 1.0D;
    }

    /** Twice a second: has a horde come for this caller (or gone)? The System says so once a wave. */
    public static void hordeCheck(ServerPlayer sp) {
        boolean in = com.dusklegion.compat.TycoonBridge.inWave(sp) && DuskData.profile(sp.server, sp.getUUID()).deployedCount() > 0;
        Boolean was = HORDE.put(sp.getUUID(), in);
        if (in && (was == null || !was)) {
            DLNetwork.sendTo(sp, new com.dusklegion.network.SystemPacket(com.dusklegion.network.SystemPacket.HORDE, "", "", 0));
            DuskLegion.LOGGER.info("Dusk Legion: {}'s legion stands against a horde", sp.getScoreboardName());
        }
    }

    /** Set a shadow's calling (or -1: the one its kind takes to). A Herald must be of Wraith rank or better. */
    public static void setCalling(ServerPlayer player, LegionRecord r, int index, boolean quiet) {
        Calling c = index < 0 ? null : Calling.byIndex(index);
        if (c != null && c.minRank > r.rank) {
            if (!quiet) {
                player.displayClientMessage(Component.translatable("message.dusklegion.calling_rank", r.label(),
                        Component.translatable("calling.dusklegion." + c.id), Component.translatable("rank.dusklegion."
                                + com.dusklegion.data.Progression.RANKS[c.minRank])).withStyle(ChatFormatting.GRAY), true);
            }
            return;
        }
        r.calling = c == null ? -1 : c.ordinal();
        Calling eff = Callings.ofRecord(r);
        if (r.deployed && r.entity != null && Shadows.find(player.server, r.entity) instanceof Mob mob) {
            CompoundTag tag = mob.getPersistentData().getCompound(Shadows.KEY);
            eff = c != null ? c : Calling.byIndex(tag.contains("Natural") ? tag.getInt("Natural") : Calling.natural(mob).ordinal());
            tag.putInt("Calling", eff.ordinal());
            for (ServerPlayer sp : player.serverLevel().players()) {
                if (sp.distanceToSqr(mob) < 160.0D * 160.0D) {
                    DLNetwork.sendTo(sp, new com.dusklegion.network.ShadowInfoPacket(mob.getId(), true, sp.getUUID().equals(Shadows.owner(mob)),
                            r.rank, eff.ordinal()));
                }
            }
            puff(mob, true);
        }
        if (!quiet) {
            player.displayClientMessage(Component.translatable("message.dusklegion.calling_set", r.label(),
                    Component.translatable("calling.dusklegion." + eff.id)).withStyle(ChatFormatting.GRAY), true);
        }
        if (logged++ < 30) {
            DuskLegion.LOGGER.info("Dusk Legion: {}'s shadow {} takes the {} calling", player.getScoreboardName(), r.type, eff.id);
        }
    }

    private static void save(LegionRecord r, Mob mob) {
        CompoundTag nbt = Echoes.snapshot(mob);
        nbt.putFloat("Health", mob.getHealth());
        nbt.remove("ForgeData");
        nbt.remove("NoGravity");
        r.nbt = nbt;
    }

    /** A shadow that sank (Mind): it waits in its caller's shadow, still in the field. */
    static void submerge(ServerLevel level, LegionRecord r, Mob mob) {
        save(r, mob);
        r.entity = null;
        r.submerged = true;
        r.deployed = true;
        mob.ejectPassengers();
        mob.discard();
        ServerPlayer owner = level.getServer().getPlayerList().getPlayer(Shadows.owner(mob) == null ? new UUID(0, 0) : Shadows.owner(mob));
        if (owner != null) {
            Ascension.syncLegion(owner);
        }
    }

    /** Up out of the ground beside its caller (the stance changed, it was called by hand). */
    @Nullable
    public static Mob riseBeside(ServerPlayer player, LegionRecord r) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        Vec3 at = spotNear(player, p.legion.indexOf(r));
        Mob mob = deploy(player.serverLevel(), player.getUUID(), r, at, true);
        if (mob != null) {
            Mind.rise(mob);
        }
        return mob;
    }

    /** Out of the ground behind a foe, already turned on it (a shooter rises beside its caller instead). */
    @Nullable
    public static Mob surfaceAt(ServerPlayer player, LegionRecord r, LivingEntity foe) {
        ServerLevel level = player.serverLevel();
        Vec3 away = com.dusklegion.nature.Arts.flat(foe.position().subtract(player.position()));
        Vec3 at = null;
        for (int i = 0; i < 8 && at == null; i++) {
            double ang = (i - 3.5D) * 0.6D;
            Vec3 dir = new Vec3(away.x * Math.cos(ang) - away.z * Math.sin(ang), 0, away.x * Math.sin(ang) + away.z * Math.cos(ang));
            at = groundAt(level, null, foe.position().add(dir.scale(foe.getBbWidth() * 0.5D + 1.4D)), foe.getY());
        }
        if (at == null) {
            at = spotNear(player, r.id.hashCode() & 7);
        }
        Mob mob = deploy(level, player.getUUID(), r, at, true);
        if (mob == null) {
            return null;
        }
        if (Shadows.ranged(mob)) {
            Vec3 near = spotNear(player, r.id.hashCode() & 7);
            mob.moveTo(near.x, near.y, near.z, mob.getYRot(), 0.0F);
        } else if (!fits(mob, mob.position())) {
            Vec3 near = spotNear(player, r.id.hashCode() & 7);
            mob.moveTo(near.x, near.y, near.z, mob.getYRot(), 0.0F);
        }
        float yaw = (float) (Math.toDegrees(Math.atan2(foe.getZ() - mob.getZ(), foe.getX() - mob.getX())) - 90.0D);
        mob.setYRot(yaw);
        mob.setYHeadRot(yaw);
        mob.setYBodyRot(yaw);
        Mind.rise(mob);
        Shadows.setTarget(mob, foe);
        Mind.state(mob).lastFight = level.getGameTime();
        return mob;
    }

    /** At most two summon / dismiss sounds a tick: calling out a whole legion should not be a wall of noise. */
    private static long soundTick = -1;
    private static int soundsThisTick;

    private static void sound(ServerLevel level, double x, double y, double z, net.minecraft.sounds.SoundEvent ev, float pitch) {
        long t = level.getGameTime();
        if (t != soundTick) {
            soundTick = t;
            soundsThisTick = 0;
        }
        if (soundsThisTick++ < 2) {
            level.playSound(null, x, y, z, ev, SoundSource.PLAYERS, 0.55F, pitch);
        }
    }

    /** A dark burst where a shadow comes or goes. */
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

    /** Summon a resting shadow: into its caller's shadow when the legion lurks, else up beside them. */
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
        if (p.fieldCount() >= p.capacity()) {
            DLNetwork.sendTo(player, new EventPacket(EventPacket.DENIED, 0, 0, 0.0F, "capacity"));
            return false;
        }
        if (p.stance() == Stance.LURK) {
            r.deployed = true;
            r.submerged = true;
            r.entity = null;
            player.serverLevel().sendParticles(DLParticles.ASH.get(), player.getX(), player.getY() + 0.1D, player.getZ(), 20, 0.4D, 0.05D, 0.4D, 0.01D);
            return true;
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

    /** Standing ground near a point (within a few blocks up or down of a height), with room for this mob if one is given. */
    @Nullable
    public static Vec3 groundAt(ServerLevel level, @Nullable Mob mob, Vec3 spot, double nearY) {
        BlockPos col = BlockPos.containing(spot.x, nearY + 2.0D, spot.z);
        for (int dy = 0; dy > -6; dy--) {
            BlockPos p = col.above(dy);
            if (!level.getBlockState(p.below()).getCollisionShape(level, p.below()).isEmpty()
                    && level.getBlockState(p).getCollisionShape(level, p).isEmpty()
                    && level.getBlockState(p.above()).getCollisionShape(level, p.above()).isEmpty()) {
                Vec3 at = new Vec3(spot.x, p.getY(), spot.z);
                if (mob == null || fits(mob, at)) {
                    return at;
                }
            }
        }
        return null;
    }

    /** Would this mob fit standing at that point? */
    public static boolean fits(Mob mob, Vec3 at) {
        AABB box = mob.getBoundingBox().move(at.x - mob.getX(), at.y - mob.getY(), at.z - mob.getZ());
        return mob.level().noCollision(mob, box);
    }

    public static void summonAll(ServerPlayer player) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        int n = 0;
        for (LegionRecord r : new ArrayList<>(p.legion)) {
            if (p.fieldCount() >= p.capacity()) {
                break;
            }
            long now = player.server.overworld().getGameTime();
            if (!r.deployed && r.restUntil <= now && summon(player, r)) {
                n++;
            }
        }
        if (n > 0 && p.stance() == Stance.LURK) {
            player.displayClientMessage(Component.translatable("message.dusklegion.into_shadow", p.fieldCount())
                    .withStyle(ChatFormatting.GRAY), true);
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

    /** After a log-in, a respawn or a portal: bring back the shadows that were out (sunk ones stay sunk). */
    public static void redeploy(ServerPlayer player) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        if (Names.fill(p, player.getRandom())) {
            DuskData.dirty(player.server);
        }
        int i = 0;
        long now = player.server.overworld().getGameTime();
        for (LegionRecord r : p.legion) {
            if (r.tempUntil > 0L) {
                r.tempUntil = 0L;
                r.deployed = false;
                r.submerged = false;
                r.entity = null;
                continue;
            }
            if (r.deployed && r.entity == null && !r.submerged) {
                if (p.stance() == Stance.LURK) {
                    r.submerged = true;
                    continue;
                }
                r.deployed = false;
                if (i < p.capacity() && r.restUntil <= now) {
                    deploy(player.serverLevel(), player.getUUID(), r, spotNear(player, i++));
                }
            }
        }
        Ascension.sync(player);
        Ascension.syncLegion(player);
    }

    /** Change how the legion carries itself. */
    public static void setStance(ServerPlayer player, Stance stance) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        p.stance = stance.ordinal();
        if (stance == Stance.GUARD) {
            p.post = player.blockPosition();
            p.postDim = player.level().dimension().location().toString();
        }
        if (stance == Stance.LURK) {
            for (LegionRecord r : p.legion) {
                if (r.deployed && r.entity != null && r.tempUntil == 0L) {
                    Entity e = Shadows.find(player.server, r.entity);
                    if (e instanceof Mob mob && mob.getFirstPassenger() != player && mob.getTarget() == null) {
                        Mind.sink(mob);
                    }
                }
            }
        }
        player.displayClientMessage(Component.translatable("message.dusklegion.stance",
                Component.translatable("stance.dusklegion." + stance.id)).withStyle(ChatFormatting.GRAY), true);
        if (logged++ < 30) {
            DuskLegion.LOGGER.info("Dusk Legion: {}'s legion takes the {} stance", player.getScoreboardName(), stance.id);
        }
        DuskData.dirty(player.server);
        Ascension.sync(player);
    }

    /** Call a sunk (or resting-in-the-field) shadow up beside its caller by hand: it stays up a minute. */
    @Nullable
    public static Mob callUp(ServerPlayer player, LegionRecord r) {
        long now = player.server.overworld().getGameTime();
        if (r.restUntil > now) {
            DLNetwork.sendTo(player, new EventPacket(EventPacket.DENIED, 0, (int) (r.restUntil - now), 0.0F, "resting"));
            return null;
        }
        r.heldUntil = now + 1200L;
        if (r.entity != null) {
            Entity e = Shadows.find(player.server, r.entity);
            if (e instanceof Mob mob) {
                return mob;
            }
        }
        if (!r.deployed) {
            Profile p = DuskData.profile(player.server, player.getUUID());
            if (p.fieldCount() >= p.capacity()) {
                DLNetwork.sendTo(player, new EventPacket(EventPacket.DENIED, 0, 0, 0.0F, "capacity"));
                return null;
            }
        }
        return riseBeside(player, r);
    }

    /**
     * Arise: every shadow of the legion that is not out and not re-forming rises round its caller for thirty seconds,
     * past the field limit. Returns how many rose.
     */
    public static int arise(ServerPlayer player) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        long now = player.server.overworld().getGameTime();
        int n = 0;
        for (LegionRecord r : p.legion) {
            if (r.restUntil > now) {
                continue;
            }
            if (r.deployed && r.submerged) {
                if (riseBeside(player, r) != null) {
                    n++;
                }
                continue;
            }
            if (r.deployed) {
                continue;
            }
            double a = n * 2.39996D;
            double rad = 3.0D + (n % 4) * 1.3D;
            Vec3 spot = groundAt(player.serverLevel(), null, player.position().add(Math.cos(a) * rad, 0, Math.sin(a) * rad), player.getY());
            Mob mob = deploy(player.serverLevel(), player.getUUID(), r, spot == null ? spotNear(player, n) : spot, true);
            if (mob != null) {
                r.tempUntil = now + 600L;
                Mind.rise(mob);
                n++;
            }
        }
        DuskData.dirty(player.server);
        Ascension.sync(player);
        Ascension.syncLegion(player);
        return n;
    }

    /** A short-lived shadow called by an art (a bee's swarm, a silverfish's infestation): no record, gone when its time is up. */
    @Nullable
    public static Mob spawnTransient(ServerLevel level, Mob summoner, String typeId, Vec3 at, int lifetime, @Nullable LivingEntity target) {
        EntityType<?> type = EntityType.byString(typeId).orElse(null);
        UUID owner = Shadows.owner(summoner);
        if (type == null || owner == null) {
            return null;
        }
        // never more than eight little shadows of one caller about at once
        UUID own = owner;
        if (level.getEntitiesOfClass(Mob.class, summoner.getBoundingBox().inflate(32.0D),
                m -> Shadows.isTransient(m) && own.equals(Shadows.owner(m))).size() >= 8) {
            return null;
        }
        Entity e = type.create(level);
        if (!(e instanceof Mob mob)) {
            if (e != null) {
                e.discard();
            }
            return null;
        }
        Vec3 spot = groundAt(level, null, at, at.y);
        if (spot == null) {
            spot = at;
        }
        mob.moveTo(spot.x, spot.y, spot.z, level.random.nextFloat() * 360.0F, 0.0F);
        Shadows.tagTransient(mob, owner, level.getGameTime() + lifetime, Shadows.rank(summoner));
        mob.setPersistenceRequired();
        level.addFreshEntity(mob);
        for (ServerPlayer sp : level.players()) {
            if (sp.distanceToSqr(mob) < 160.0D * 160.0D) {
                DLNetwork.sendTo(sp, new com.dusklegion.network.ShadowInfoPacket(mob.getId(), true, sp.getUUID().equals(owner), Shadows.rank(summoner)));
            }
        }
        puff(mob, true);
        if (target != null && Shadows.mayAttack(mob, target)) {
            Shadows.setTarget(mob, target);
        }
        return mob;
    }

    public static void action(ServerPlayer player, ActionPacket m) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        LegionRecord r = p.record(m.record());
        switch (m.action()) {
            case ActionPacket.SPEND -> {
                com.dusklegion.data.Stat[] all = com.dusklegion.data.Stat.values();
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
                    ShadowEvents.returnGear(player, r);
                    for (net.minecraft.nbt.Tag t : r.pack) {
                        net.minecraft.world.item.ItemStack st = net.minecraft.world.item.ItemStack.of((CompoundTag) t);
                        if (!st.isEmpty()) {
                            net.minecraftforge.items.ItemHandlerHelper.giveItemToPlayer(player, st);
                        }
                    }
                    p.legion.remove(r);
                    player.displayClientMessage(Component.translatable("message.dusklegion.released", r.label()).withStyle(ChatFormatting.GRAY), true);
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
            case ActionPacket.STANCE -> {
                Stance now = p.stance();
                Stance next = m.stat() >= 100 ? now.step(m.stat() == 100 ? 1 : -1) : Stance.byIndex(m.stat());
                setStance(player, next);
            }
            case ActionPacket.GIFT -> {
                if (r != null) {
                    com.dusklegion.nature.Gifts.useFromScreen(player, r);
                }
            }
            case ActionPacket.DASH -> com.dusklegion.ability.Dash.perform(player);
            case ActionPacket.RISE -> {
                if (r != null) {
                    callUp(player, r);
                }
            }
            case ActionPacket.OPEN -> {
            }
            case ActionPacket.CALLING -> {
                if (r != null) {
                    setCalling(player, r, m.stat(), false);
                }
            }
            case ActionPacket.ARM -> {
                // hand it the weapon or armour in your hand, or (holding neither) take back what you lent it
                if (r != null && r.deployed && r.entity != null && Shadows.find(player.server, r.entity) instanceof Mob mob) {
                    if (Shadows.gearSlot(player.getMainHandItem()) != null) {
                        ShadowEvents.equip(player, mob, player.getMainHandItem());
                    } else {
                        ShadowEvents.takeBack(player, mob);
                    }
                }
            }
            case ActionPacket.CALLING_KIND -> {
                if (r != null) {
                    int n = 0;
                    for (LegionRecord o : p.legion) {
                        if (o.type.equals(r.type)) {
                            setCalling(player, o, m.stat(), o != r);
                            n++;
                        }
                    }
                }
            }
            default -> {
                return;
            }
        }
        DuskData.dirty(player.server);
        Ascension.sync(player);
        Ascension.syncLegion(player);
    }

    public static void rename(ServerPlayer player, UUID record, String name) {
        Profile p = DuskData.profile(player.server, player.getUUID());
        LegionRecord r = p.record(record);
        String clean = name == null ? "" : name.replaceAll("[^\\p{L}\\p{N} '\\-]", "").trim();
        if (r == null || clean.isEmpty() || clean.length() > 20) {
            return;
        }
        r.given = clean;
        DuskData.dirty(player.server);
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
