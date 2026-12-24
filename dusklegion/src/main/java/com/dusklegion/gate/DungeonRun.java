package com.dusklegion.gate;

import com.dusklegion.DuskLegion;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.EventPacket;
import com.dusklegion.progress.Ascension;
import com.dusklegion.registry.DLEntities;
import com.dusklegion.registry.DLParticles;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * A dungeon being fought through. Stepping into a room seals its doorways with bars and calls up its dead; the bars
 * lift when the last of them falls. The last hall holds the gate's master: when it falls the bars lift, a chest of
 * spoils appears, a way-out gate opens beside it, everyone inside gains experience, and the gate closes a few minutes
 * later. Left empty for half a minute, a room's half-fought dead fade and the room waits for the next try.
 */
public final class DungeonRun {
    public static final String TAG = "dusklegion_dungeon";
    public static final String MASTER = "dusklegion_gate_master";
    public static final String LIEUTENANT = "dusklegion_gate_lieutenant";
    /** Gate bounties (dollars, paid through TaCZ Tycoon when it is there) to everyone inside when the master falls. */
    private static final double[] BOUNTY = {250.0D, 700.0D, 2000.0D, 5000.0D, 12000.0D};
    /** The gate's dead about to come up: by room, where and when (and whether it is an archer's spot). */
    private static final Map<Long, List<long[]>> EMERGING = new HashMap<>();
    /** The gauntlet's blade rows about to strike: by room, the row and when. */
    private static final Map<Long, List<long[]>> BLADES = new HashMap<>();
    /** Which seal-stone a player last stood on, and who has been told what lies ahead (and when). */
    private static final Map<String, Integer> LAST_STEP = new HashMap<>();
    private static final Map<String, Long> TOLD = new HashMap<>();
    private static final UUID HP_ID = UUID.fromString("9c1d6e2a-4b3f-4e8a-a1c2-7d6e5f4a3b2c");
    private static final UUID DMG_ID = UUID.fromString("1f2e3d4c-5b6a-4978-8c9d-0e1f2a3b4c5d");
    private static final UUID OMEN_HP = UUID.fromString("5a7c1e3b-2d4f-4b6a-9e8d-1c2b3a4f5e6d");
    private static final UUID OMEN_DMG = UUID.fromString("6b8d2f4c-3e5a-4c7b-8f9e-2d3c4b5a6f7e");
    private static final UUID OMEN_SPD = UUID.fromString("7c9e3a5d-4f6b-4d8c-9a0f-3e4d5c6b7a8f");
    private static final UUID OMEN_ARM = UUID.fromString("8d0f4b6e-5a7c-4e9d-8b1a-4f5e6d7c8b9a");
    private static final UUID OMEN_TGH = UUID.fromString("9e1a5c7f-6b8d-4f0e-9c2b-5a6f7e8d9c0b");
    private static final UUID RANK_DMG = UUID.fromString("0f2a6d8b-7c9e-4a1f-8d3b-6e7f8a9b0c1d");
    private static final UUID RANK_ARM = UUID.fromString("1a3b7e9c-8d0f-4b2a-9e4c-7f8a9b0c1d2e");
    private static final UUID[] ALL_MODS = {HP_ID, DMG_ID, OMEN_HP, OMEN_DMG, OMEN_SPD, OMEN_ARM, OMEN_TGH, RANK_DMG, RANK_ARM};
    private static final String[] LIEUTENANTS = {"the Gatewarden", "the Ashen Reeve", "the Hollow Sentinel", "the Keeper of Bars",
            "the Unburied", "the Marrow Knight", "the Pale Herald", "the Grave Steward", "the Cinder Thane", "the Last Watch"};
    private static final Map<Integer, ServerBossEvent> BARS = new HashMap<>();
    /** Lieutenants' bars, by dungeon. */
    private static final Map<Integer, ServerBossEvent> LT_BARS = new HashMap<>();

    private DungeonRun() {
    }

    static void tick(ServerLevel level, Dungeon d, long now) {
        AABB all = d.bounds();
        List<ServerPlayer> inside = new ArrayList<>();
        for (ServerPlayer sp : level.players()) {
            if (all.contains(sp.position()) && sp.isAlive() && !sp.isSpectator()) {
                inside.add(sp);
            }
        }
        ServerBossEvent bar = BARS.get(d.id);
        if (inside.isEmpty()) {
            if (d.emptySince < 0L) {
                d.emptySince = now;
            } else if (now - d.emptySince > 600L) {
                reset(level, d);
                d.emptySince = now;
            }
            if (bar != null) {
                bar.removeAllPlayers();
            }
            ServerBossEvent lb = LT_BARS.get(d.id);
            if (lb != null) {
                lb.removeAllPlayers();
            }
            return;
        }
        d.emptySince = -1L;
        shrineAmbience(level, d, inside);
        GateHazards.dungeonTick(level, d, inside, now);
        for (int i = 0; i < d.rooms.size(); i++) {
            Dungeon.Room room = d.rooms.get(i);
            if (room.kind == Dungeon.Room.SANCTUARY) {
                sanctuary(level, d, room, i, inside, now);
            }
            if (!room.start && (room.state == 0 || room.side || room.kind == Dungeon.Room.SANCTUARY)) {
                preview(d, room, i, inside, now);
            }
            if (room.start || room.state == 2) {
                continue;
            }
            if (room.state == 0) {
                AABB box = room.inside();
                boolean someoneIn = false;
                for (ServerPlayer sp : inside) {
                    if (box.intersects(sp.getBoundingBox())) {
                        someoneIn = true;
                        break;
                    }
                }
                if (someoneIn && !inDoorway(room, inside)) {
                    begin(level, d, room, i, inside);
                }
                continue;
            }
            // fighting (a hall no one is near enough to keep loaded waits as it is: its dead are not gone, only asleep)
            if (!level.isPositionEntityTicking(room.centre())) {
                continue;
            }
            int alive = 0;
            for (UUID u : room.mobs) {
                Entity e = level.getEntity(u);
                if (e instanceof LivingEntity le && le.isAlive()) {
                    alive++;
                    if (e instanceof Mob rm && now % 5 == 0) {
                        GateRoles.tick(level, d, rm, now);
                    }
                    // the dead of a sealed room do not wander off through walls or get stuck: back inside if they slip out
                    if (!room.inside().inflate(2.0D).contains(le.position()) && e instanceof Mob m) {
                        BlockPos c = GateHazards.safe(level, room, room.centre());
                        m.teleportTo(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D);
                    }
                }
            }
            if (room.kind == Dungeon.Room.RUNES && !room.master) {
                runes(level, d, room, inside, now);
            }
            GateHazards.roomTick(level, d, room, i, inside, now);
            boolean waiting = emergeDue(level, d, room, i, inside, now);
            if (!room.master && room.pending > 0 && !waiting && alive <= Math.max(1, room.waveSize / 4)) {
                emerge(level, d, room, i, inside, now);
                waiting = true;
            }
            if (!room.master) {
                switch (room.kind) {
                    case Dungeon.Room.GAUNTLET -> gauntlet(level, d, room, i, inside, now);
                    case Dungeon.Room.HOLD -> hold(level, d, room, i, inside, now);
                    case Dungeon.Room.SEALS -> seals(level, d, room, i, inside, now);
                    case Dungeon.Room.PYRE -> pyre(level, d, room, i, inside, now);
                    case Dungeon.Room.LIGHTLESS -> lightless(level, d, room, i, inside, now);
                    default -> {
                    }
                }
            }
            if (room.master) {
                LivingEntity boss = d.boss == null ? null : level.getEntity(d.boss) instanceof LivingEntity le ? le : null;
                if (bar != null) {
                    for (ServerPlayer sp : inside) {
                        bar.addPlayer(sp);
                    }
                    if (boss != null) {
                        bar.setProgress(Math.max(0.0F, boss.getHealth() / Math.max(1.0F, boss.getMaxHealth())));
                    }
                }
                if (boss == null || !boss.isAlive()) {
                    finish(level, d, room, inside, now);
                }
            } else {
                ServerBossEvent lb = LT_BARS.get(d.id);
                if (room.lieutenant != null && lb != null) {
                    LivingEntity lt = level.getEntity(room.lieutenant) instanceof LivingEntity le ? le : null;
                    if (lt != null && lt.isAlive()) {
                        for (ServerPlayer sp : inside) {
                            lb.addPlayer(sp);
                        }
                        lb.setProgress(Math.max(0.0F, lt.getHealth() / Math.max(1.0F, lt.getMaxHealth())));
                    } else {
                        LT_BARS.remove(d.id).removeAllPlayers();
                        String title = lb.getName().getString();
                        for (ServerPlayer sp : inside) {
                            com.dusklegion.compat.TycoonBridge.payBounty(sp, BOUNTY[d.tier.ordinal()] / 5.0D, title.isEmpty() ? "a gate lieutenant" : title);
                            Ascension.giveXp(sp, d.tier.xp / 5);
                            sp.displayClientMessage(Component.translatable("message.dusklegion.lieutenant_falls", d.tier.xp / 5), true);
                        }
                        level.playSound(null, room.centre(), SoundEvents.WITHER_SKELETON_DEATH, SoundSource.HOSTILE, 1.0F, 0.6F);
                        DuskLegion.LOGGER.info("Dusk Legion: gate #{} lieutenant falls", d.id);
                    }
                }
            }
            if (!room.master && alive == 0 && room.pending == 0 && !waiting && trialDone(room, now)) {
                room.state = 2;
                unseal(level, room);
                EMERGING.remove(key(d, i));
                BLADES.remove(key(d, i));
                spoils(level, d, room, inside);
                for (ServerPlayer sp : inside) {
                    sp.displayClientMessage(Component.translatable("message.dusklegion.room_cleared"), true);
                }
                if (room.kind == Dungeon.Room.VAULT) {
                    vault(level, d, room, inside);
                }
                level.playSound(null, room.centre(), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 0.8F, 0.7F);
                Gates.syncAll(level.getServer());
            }
        }
        DungeonData.get(level.getServer()).setDirty();
    }

    private static long key(Dungeon d, int index) {
        return ((long) d.id << 8) | index;
    }

    private static void tell(List<ServerPlayer> inside, String key) {
        for (ServerPlayer sp : inside) {
            sp.displayClientMessage(Component.translatable(key), true);
        }
    }

    private static long gauntletTicks(GateTier t) {
        return (20L + 4L * t.ordinal()) * 20L;
    }

    private static long holdTicks(GateTier t) {
        return (40L + 5L * t.ordinal()) * 20L;
    }

    /** Has a timed or puzzle hall's trial been met (the others have none)? */
    private static boolean trialDone(Dungeon.Room room, long now) {
        return switch (room.kind) {
            case Dungeon.Room.GAUNTLET, Dungeon.Room.HOLD, Dungeon.Room.PYRE -> now >= room.timer;
            case Dungeon.Room.SEALS -> room.step >= 4;
            default -> true;
        };
    }

    /**
     * What the halls call up: the gate's own kind's creatures and its beasts (twice as likely), and other mods' armed dead
     * when they are there (twice as likely too).
     */
    private static List<String> pool(Dungeon d) {
        GateTier t = d.tier;
        List<String> pool = new ArrayList<>(d.type.mobs);
        for (String b : d.type.beasts) {
            pool.add(b);
            pool.add(b);
        }
        for (String extra : t.extraMobs) {
            if (EntityType.byString(extra).isPresent()) {
                pool.add(extra);
                pool.add(extra);
            }
        }
        return pool;
    }

    /** Those that shoot, for a balcony hall's walkways. */
    private static List<String> archers(GateTier t) {
        List<String> out = new ArrayList<>();
        for (String id : new String[]{"minecraft:skeleton", "minecraft:stray", "minecraft:pillager", "tacztycoon:gunner_zombie",
                "tacztycoon:soldier_zombie", "minecraft:blaze", "minecraft:witch"}) {
            boolean fits = switch (id) {
                case "minecraft:skeleton" -> t.ordinal() <= 1;
                case "minecraft:stray", "minecraft:pillager" -> t.ordinal() >= 1;
                case "minecraft:blaze" -> t == GateTier.CRIMSON;
                case "minecraft:witch" -> t.ordinal() >= 3;
                default -> true;
            };
            if (fits && EntityType.byString(id).isPresent()) {
                out.add(id);
            }
        }
        return out.isEmpty() ? List.of("minecraft:skeleton") : out;
    }

    /**
     * The next wave: where each will stand up, chosen as far from the players as the hall allows (archers on a balcony
     * hall's walkways), marked on the floor a second and a half before they come.
     */
    private static void emerge(ServerLevel level, Dungeon d, Dungeon.Room room, int index, List<ServerPlayer> inside, long now) {
        int n = Math.min(room.waveSize <= 0 ? room.pending : room.waveSize, room.pending);
        if (n <= 0) {
            return;
        }
        room.pending -= n;
        List<long[]> marks = EMERGING.computeIfAbsent(key(d, index), k -> new ArrayList<>());
        List<BlockPos> spots = new ArrayList<>();
        for (int k = 0; k < 14; k++) {
            spots.add(spot(level, room));
        }
        spots.sort(java.util.Comparator.comparingDouble(p -> -nearest(p, inside)));
        List<BlockPos> high = room.kind == Dungeon.Room.BALCONY ? new ArrayList<>(DungeonBuilder.balconySpots(room)) : List.of();
        if (!high.isEmpty()) {
            java.util.Collections.shuffle(high, new java.util.Random(now ^ index));
        }
        int hi = 0;
        for (int k = 0; k < n; k++) {
            boolean archer = !high.isEmpty() && k % 2 == 0 && hi < high.size();
            BlockPos at = archer ? high.get(hi++) : spots.get(Math.min(k, spots.size() - 1));
            marks.add(new long[]{at.asLong(), now + 30L, archer ? 1L : 0L});
            com.dusklegion.boss.Telegraph.circle(level, new net.minecraft.world.phys.Vec3(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D), 1.1F, 30, d.tier.color);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.LARGE_SMOKE, at.getX() + 0.5D, at.getY() + 0.3D, at.getZ() + 0.5D,
                    10, 0.3D, 0.1D, 0.3D, 0.01D);
        }
        level.playSound(null, room.centre(), SoundEvents.SCULK_SHRIEKER_SHRIEK, SoundSource.HOSTILE, 0.6F, 0.6F);
    }

    private static double nearest(BlockPos p, List<ServerPlayer> inside) {
        double best = Double.MAX_VALUE;
        for (ServerPlayer sp : inside) {
            best = Math.min(best, sp.distanceToSqr(p.getX() + 0.5D, p.getY(), p.getZ() + 0.5D));
        }
        return best == Double.MAX_VALUE ? 0.0D : best;
    }

    /** Raise those whose mark has come due. True while any are still to come up. */
    private static boolean emergeDue(ServerLevel level, Dungeon d, Dungeon.Room room, int index, List<ServerPlayer> inside, long now) {
        List<long[]> marks = EMERGING.get(key(d, index));
        if (marks == null || marks.isEmpty()) {
            return false;
        }
        List<String> pool = pool(d), archers = archers(d.tier);
        for (java.util.Iterator<long[]> it = marks.iterator(); it.hasNext(); ) {
            long[] m = it.next();
            if (now < m[1]) {
                continue;
            }
            it.remove();
            BlockPos at = BlockPos.of(m[0]);
            List<String> from = m[2] == 1L ? archers : pool;
            Mob mob = summon(level, d, room, from.get(level.random.nextInt(from.size())), false, at, inside);
            if (mob != null) {
                room.mobs.add(mob.getUUID());
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SCULK_SOUL, at.getX() + 0.5D, at.getY() + 0.8D, at.getZ() + 0.5D,
                        8, 0.3D, 0.5D, 0.3D, 0.02D);
            }
        }
        return !marks.isEmpty();
    }

    /**
     * The gauntlet: blades sweep across the hall in rows two wide, the dark rows and the bare rows by turns, each row marked a
     * second before it strikes. Keep to the other rows until the bars lift. Nothing else is in here with you.
     */
    private static void gauntlet(ServerLevel level, Dungeon d, Dungeon.Room room, int index, List<ServerPlayer> inside, long now) {
        List<long[]> marks = BLADES.computeIfAbsent(key(d, index), k -> new ArrayList<>());
        long start = room.timer - gauntletTicks(d.tier), e = now - start;
        boolean ax = DungeonBuilder.alongX(room);
        int lo = ax ? room.minX : room.minZ, hi = ax ? room.maxX : room.maxZ;
        int vlo = ax ? room.minZ : room.minX, vhi = ax ? room.maxZ : room.maxX;
        if (now < room.timer - 20L && e >= 20L && e % 40L == 0L) {
            int pattern = (int) ((e / 40L) % 2L);
            for (int u = lo + 1 + pattern * 2; u <= hi - 1; u += 4) {
                double cu = u + 1.0D;
                net.minecraft.world.phys.Vec3 from = ax ? new net.minecraft.world.phys.Vec3(cu, room.floorY + 1.0D, vlo)
                        : new net.minecraft.world.phys.Vec3(vlo, room.floorY + 1.0D, cu);
                com.dusklegion.boss.Telegraph.line(level, from, ax ? 0.0F : -90.0F, vhi - vlo + 1, 2.0F, 20, d.tier.color);
                marks.add(new long[]{u, now + 20L});
            }
        }
        for (java.util.Iterator<long[]> it = marks.iterator(); it.hasNext(); ) {
            long[] m = it.next();
            if (now < m[1]) {
                continue;
            }
            it.remove();
            int u = (int) m[0];
            for (LivingEntity le : level.getEntitiesOfClass(LivingEntity.class, room.inside())) {
                double along = ax ? le.getX() : le.getZ();
                if (along >= u && along < u + 2.0D && !le.getPersistentData().contains(TAG)) {
                    le.hurt(level.damageSources().magic(), 3.0F + d.tier.ordinal() * 1.5F);
                    double push = level.random.nextBoolean() ? 0.7D : -0.7D;
                    le.setDeltaMovement(le.getDeltaMovement().add(ax ? push : 0.0D, 0.3D, ax ? 0.0D : push));
                    le.hurtMarked = true;
                }
            }
            for (int v = vlo; v <= vhi; v += 2) {
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SWEEP_ATTACK, ax ? u + 1.0D : v + 0.5D, room.floorY + 1.0D,
                        ax ? v + 0.5D : u + 1.0D, 1, 0.0D, 0.0D, 0.0D, 0.0D);
            }
            level.playSound(null, ax ? new BlockPos(u, room.floorY + 1, (vlo + vhi) / 2) : new BlockPos((vlo + vhi) / 2, room.floorY + 1, u),
                    SoundEvents.PLAYER_ATTACK_SWEEP, SoundSource.HOSTILE, 1.0F, 0.6F);
        }
        if (now % 20L == 0L) {
            countdown(inside, room, now, "message.dusklegion.gauntlet_left");
        }
    }

    private static void countdown(List<ServerPlayer> inside, Dungeon.Room room, long now, String key) {
        long secs = Math.max(0L, (room.timer - now) / 20L);
        for (ServerPlayer sp : inside) {
            if (room.inside().contains(sp.position())) {
                sp.displayClientMessage(Component.translatable(key, String.format(java.util.Locale.ROOT, "%d:%02d", secs / 60L, secs % 60L)), true);
            }
        }
    }

    /** Holding the line: the dead come in from the hall's edges every seven seconds until the time is up; then what is left crumbles. */
    private static void hold(ServerLevel level, Dungeon d, Dungeon.Room room, int index, List<ServerPlayer> inside, long now) {
        if (now < room.timer) {
            long e = now - (room.timer - holdTicks(d.tier));
            if (e % 140L == 20L) {
                int n = 2 + d.tier.ordinal() / 2 + Math.max(0, inside.size() - 1);
                room.pending += n;
                room.waveSize = n;
                emerge(level, d, room, index, inside, now);
            }
            if (now % 20L == 0L) {
                countdown(inside, room, now, "message.dusklegion.hold_left");
            }
        } else if (!room.mobs.isEmpty() || room.pending > 0) {
            for (UUID u : room.mobs) {
                Entity e = level.getEntity(u);
                if (e != null) {
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.ASH, e.getX(), e.getY() + 1.0D, e.getZ(), 20, 0.3D, 0.6D, 0.3D, 0.0D);
                    e.discard();
                }
            }
            room.mobs.clear();
            room.pending = 0;
            EMERGING.remove(key(d, index));
            tell(inside, "message.dusklegion.hold_done");
        }
    }

    private static long pyreTicks(GateTier t) {
        return (35L + 5L * t.ordinal()) * 20L;
    }

    /**
     * The pyre: the dead come from the edges every seven seconds and go for the fire in the middle. Each one at it burns it
     * down; hold them off it (a Bulwark's Challenge turns them) until the bars lift. If it goes out, its spoils are lost and
     * more of them come.
     */
    private static void pyre(ServerLevel level, Dungeon d, Dungeon.Room room, int index, List<ServerPlayer> inside, long now) {
        BlockPos c = room.centre();
        Vec3 fire = new Vec3(c.getX() + 0.5D, room.floorY + 1, c.getZ() + 0.5D);
        if (now < room.timer) {
            long e = now - (room.timer - pyreTicks(d.tier));
            if (e % 140L == 20L) {
                int n = 2 + d.tier.ordinal() / 2 + Math.max(0, inside.size() - 1);
                room.pending += n;
                room.waveSize = n;
                emerge(level, d, room, index, inside, now);
            }
            if (now % 20L == 0L && room.step > 0) {
                int at = 0;
                for (UUID u : room.mobs) {
                    if (level.getEntity(u) instanceof Mob m && m.isAlive()) {
                        LivingEntity mt = m.getTarget();
                        boolean busy = mt != null && mt.isAlive() && m.distanceTo(mt) < 4.0D;
                        if (m.position().distanceTo(fire) < 2.4D) {
                            at++;
                        } else if (!busy && com.dusklegion.shadow.Threat.tauntedBy(m, now) == null) {
                            m.getNavigation().moveTo(fire.x, fire.y, fire.z, 1.1D);
                        }
                    }
                }
                if (at > 0) {
                    room.step = Math.max(0, room.step - at * (3 + d.tier.ordinal()));
                    level.sendParticles(ParticleTypes.LARGE_SMOKE, fire.x, fire.y + 0.6D, fire.z, 10 * at, 0.4D, 0.4D, 0.4D, 0.02D);
                    if (room.step == 0) {
                        BlockPos fp = new BlockPos(c.getX(), room.floorY + 1, c.getZ());
                        if (level.getBlockState(fp).getBlock() instanceof net.minecraft.world.level.block.CampfireBlock) {
                            level.setBlock(fp, level.getBlockState(fp).setValue(net.minecraft.world.level.block.CampfireBlock.LIT, false), 2);
                        }
                        room.spoiled = true;
                        int extra = 3 + d.tier.ordinal();
                        room.pending += extra;
                        room.waveSize = extra;
                        emerge(level, d, room, index, inside, now);
                        tell(inside, "message.dusklegion.pyre_out");
                        level.playSound(null, c, SoundEvents.FIRE_EXTINGUISH, SoundSource.BLOCKS, 1.4F, 0.6F);
                        DuskLegion.LOGGER.info("Dusk Legion: gate #{} room {}: the pyre goes out", d.id, index);
                    }
                }
            }
            if (now % 20L == 0L) {
                long secs = Math.max(0L, (room.timer - now) / 20L);
                for (ServerPlayer sp : inside) {
                    if (room.inside().contains(sp.position())) {
                        sp.displayClientMessage(Component.translatable("message.dusklegion.pyre_left",
                                String.format(java.util.Locale.ROOT, "%d:%02d", secs / 60L, secs % 60L), room.step), true);
                    }
                }
            }
        } else if (!room.mobs.isEmpty() || room.pending > 0) {
            for (UUID u : room.mobs) {
                Entity e = level.getEntity(u);
                if (e != null) {
                    level.sendParticles(ParticleTypes.ASH, e.getX(), e.getY() + 1.0D, e.getZ(), 20, 0.3D, 0.6D, 0.3D, 0.0D);
                    e.discard();
                }
            }
            room.mobs.clear();
            room.pending = 0;
            EMERGING.remove(key(d, index));
            if (room.step > 0) {
                tell(inside, "message.dusklegion.pyre_held");
                DuskLegion.LOGGER.info("Dusk Legion: gate #{} room {}: the pyre is held ({}%)", d.id, index, room.step);
            }
        }
    }

    /** A brazier of a lightless hall, lit or cold. */
    private static void brazier(ServerLevel level, BlockPos p, Dungeon.Room room, boolean lit) {
        BlockPos at = new BlockPos(p.getX(), room.floorY + 1, p.getZ());
        level.setBlock(at, Blocks.CAMPFIRE.defaultBlockState().setValue(net.minecraft.world.level.block.CampfireBlock.LIT, lit), 2 | 16);
    }

    /**
     * The lightless hall: dark to everyone in it until its four braziers are kindled (stand by one for two seconds), and
     * the dead come unseen out of the dark meanwhile.
     */
    private static void lightless(ServerLevel level, Dungeon d, Dungeon.Room room, int index, List<ServerPlayer> inside, long now) {
        if (room.step >= 4 || now % 5L != 0L) {
            return;
        }
        List<BlockPos> bs = DungeonBuilder.braziers(room);
        for (ServerPlayer sp : inside) {
            if (!room.inside().contains(sp.position())) {
                continue;
            }
            sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.DARKNESS, 60, 0, false, false));
            for (int k = 0; k < bs.size(); k++) {
                BlockPos b = bs.get(k);
                if ((room.order.length == 4 && room.order[k] == 1) || sp.distanceToSqr(b.getX() + 0.5D, sp.getY(), b.getZ() + 0.5D) > 2.6D * 2.6D) {
                    continue;
                }
                String key = "kindle" + d.id + ":" + index + ":" + k;
                long prog = TOLD.getOrDefault(key, 0L) + 5L;
                TOLD.put(key, prog);
                level.sendParticles(ParticleTypes.SMALL_FLAME, b.getX() + 0.5D, room.floorY + 1.4D, b.getZ() + 0.5D, 3, 0.2D, 0.1D, 0.2D, 0.01D);
                if (prog >= 40L) {
                    if (room.order.length != 4) {
                        room.order = new int[4];
                    }
                    room.order[k] = 1;
                    room.step++;
                    TOLD.remove(key);
                    brazier(level, b, room, true);
                    level.playSound(null, b, SoundEvents.FIRECHARGE_USE, SoundSource.BLOCKS, 1.2F, 0.8F);
                    level.sendParticles(ParticleTypes.FLAME, b.getX() + 0.5D, room.floorY + 1.6D, b.getZ() + 0.5D, 30, 0.3D, 0.5D, 0.3D, 0.05D);
                    DuskLegion.LOGGER.info("Dusk Legion: gate #{} room {}: a brazier is kindled ({}/4)", d.id, index, room.step);
                    if (room.step >= 4) {
                        for (ServerPlayer o : inside) {
                            o.removeEffect(net.minecraft.world.effect.MobEffects.DARKNESS);
                        }
                        tell(inside, "message.dusklegion.lightless_done");
                    }
                }
            }
        }
        // the dead keep to the dark while it lasts
        for (UUID u : room.mobs) {
            if (level.getEntity(u) instanceof Mob m && m.isAlive()) {
                LivingEntity mt = m.getTarget();
                if (mt == null || m.distanceTo(mt) > 4.0D) {
                    m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.INVISIBILITY, 10, 0, false, false));
                }
            }
        }
    }

    /** A seal pillar's lamp, lit or dark. */
    private static void lamp(ServerLevel level, Dungeon.Room room, BlockPos pillar, boolean lit) {
        level.setBlock(new BlockPos(pillar.getX(), room.floorY + 2, pillar.getZ()),
                Blocks.REDSTONE_LAMP.defaultBlockState().setValue(net.minecraft.world.level.block.RedstoneLampBlock.LIT, lit), 2 | 16);
    }

    /**
     * The hall of seals: the four seals light one by one in an order; step on the stones in front of them in that order. A
     * wrong step puts them all out, calls up some of the gate's dead, and shows the order again.
     */
    private static void seals(ServerLevel level, Dungeon d, Dungeon.Room room, int index, List<ServerPlayer> inside, long now) {
        if (room.order.length != 4 || room.step >= 4) {
            return;
        }
        List<BlockPos> pillars = DungeonBuilder.sealPillars(room), steps = DungeonBuilder.sealSteps(room);
        long e = now - room.timer;
        if (e >= 0L && e < 80L) {
            int k = (int) (e / 20L);
            if (e % 20L == 0L) {
                lamp(level, room, pillars.get(room.order[k]), true);
                level.playSound(null, pillars.get(room.order[k]).above(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.4F, 0.8F + k * 0.2F);
            } else if (e % 20L == 15L) {
                lamp(level, room, pillars.get(room.order[k]), false);
            }
            return;
        }
        if (e < 0L) {
            return;
        }
        for (ServerPlayer sp : inside) {
            BlockPos under = sp.blockPosition();
            int at = -1;
            for (int k = 0; k < 4; k++) {
                if (steps.get(k).getX() == under.getX() && steps.get(k).getZ() == under.getZ() && Math.abs(under.getY() - (room.floorY + 1)) <= 1) {
                    at = k;
                }
            }
            String pk = d.id + ":" + sp.getUUID();
            Integer last = LAST_STEP.get(pk);
            if (at < 0) {
                LAST_STEP.remove(pk);
                continue;
            }
            if (last != null && last == at) {
                continue;
            }
            LAST_STEP.put(pk, at);
            boolean done = false;
            for (int k = 0; k < room.step; k++) {
                done |= room.order[k] == at;
            }
            if (done) {
                continue;
            }
            if (room.order[room.step] == at) {
                lamp(level, room, pillars.get(at), true);
                level.playSound(null, pillars.get(at).above(), SoundEvents.NOTE_BLOCK_CHIME.value(), SoundSource.BLOCKS, 1.4F, 0.8F + room.step * 0.2F);
                room.step++;
                if (room.step >= 4) {
                    tell(inside, "message.dusklegion.seals_done");
                    level.playSound(null, room.centre(), SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 1.0F, 0.8F);
                    DuskLegion.LOGGER.info("Dusk Legion: gate #{} room {}: the seals are broken", d.id, index);
                    return;
                }
            } else {
                for (BlockPos p : pillars) {
                    lamp(level, room, p, false);
                }
                room.step = 0;
                int n = 2 + d.tier.ordinal();
                room.pending += n;
                room.waveSize = n;
                emerge(level, d, room, index, inside, now);
                room.timer = now + 50L;
                level.playSound(null, room.centre(), SoundEvents.WITHER_SKELETON_HURT, SoundSource.HOSTILE, 1.0F, 0.5F);
                tell(inside, "message.dusklegion.seals_wrong");
                DuskLegion.LOGGER.info("Dusk Legion: gate #{} room {}: a wrong seal", d.id, index);
                return;
            }
        }
    }

    /** A sanctuary: those inside heal and eat a little; nothing of the gate's follows them in. */
    private static void sanctuary(ServerLevel level, Dungeon d, Dungeon.Room room, int index, List<ServerPlayer> inside, long now) {
        if (now % 40L != 0L) {
            return;
        }
        for (ServerPlayer sp : inside) {
            if (!room.inside().contains(sp.position())) {
                continue;
            }
            sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.REGENERATION, 60, 1, true, true));
            sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.SATURATION, 2, 0, true, false));
            String k = d.id + ":" + index + ":" + sp.getUUID();
            if (!TOLD.containsKey("s" + k)) {
                TOLD.put("s" + k, now);
                sp.displayClientMessage(Component.translatable("message.dusklegion.sanctuary"), true);
                DuskLegion.LOGGER.info("Dusk Legion: {} rests in a sanctuary of gate #{}", sp.getScoreboardName(), d.id);
            }
        }
    }

    /** Standing in a doorway: what is through it (a hall's kind, a sanctuary, a treasure room), told once in a while. */
    private static void preview(Dungeon d, Dungeon.Room room, int index, List<ServerPlayer> inside, long now) {
        for (ServerPlayer sp : inside) {
            boolean there = false;
            for (BlockPos s : room.seals) {
                if (sp.getBoundingBox().inflate(1.5D, 0.0D, 1.5D).intersects(new AABB(s))) {
                    there = true;
                    break;
                }
            }
            if (!there || room.inside().contains(sp.position())) {
                continue;
            }
            String k = "p" + d.id + ":" + index + ":" + sp.getUUID();
            Long last = TOLD.get(k);
            if (last != null && now - last < 100L) {
                continue;
            }
            TOLD.put(k, now);
            String kind = room.master ? "master" : switch (room.kind) {
                case Dungeon.Room.SHRINE -> "shrine";
                case Dungeon.Room.VAULT -> "vault";
                case Dungeon.Room.LIEUTENANT -> "lieutenant";
                case Dungeon.Room.WATCHERS -> "watchers";
                case Dungeon.Room.RUNES -> "runes";
                case Dungeon.Room.SANCTUARY -> "sanctuary";
                case Dungeon.Room.TREASURE -> room.state == 0 ? "treasure_guarded" : "treasure";
                case Dungeon.Room.GAUNTLET -> "gauntlet";
                case Dungeon.Room.HOLD -> "hold";
                case Dungeon.Room.BALCONY -> "balcony";
                case Dungeon.Room.SEALS -> "seals";
                case Dungeon.Room.PYRE -> "pyre";
                case Dungeon.Room.MIRROR -> "mirror";
                case Dungeon.Room.LIGHTLESS -> "lightless";
                default -> "hall";
            };
            sp.displayClientMessage(Component.translatable("message.dusklegion.ahead", Component.translatable("hall.dusklegion." + kind)), true);
        }
    }

    /** A hall's spoils, once, when it is cleared: a barrel near the middle (the seals give a chest). Not the vault: it has its own. */
    private static void spoils(ServerLevel level, Dungeon d, Dungeon.Room room, List<ServerPlayer> inside) {
        if (room.spoiled || room.kind == Dungeon.Room.VAULT || room.kind == Dungeon.Room.SANCTUARY || room.start) {
            return;
        }
        room.spoiled = true;
        BlockPos c = room.centre();
        for (int[] o : new int[][]{{1, 1}, {-1, 1}, {1, -1}, {-1, -1}, {2, 0}, {0, 2}, {-2, 0}, {0, -2}}) {
            BlockPos p = new BlockPos(c.getX() + o[0], room.floorY + 1, c.getZ() + o[1]);
            if (!GateHazards.standable(level, p) && GateHazards.standable(level, p.above())) {
                p = p.above(); // on a dais
            }
            if (GateHazards.standable(level, p)) {
                DungeonBuilder.cache(level, p.getX(), p.getY(), p.getZ(), d.tier,
                        room.kind == Dungeon.Room.SEALS || room.kind == Dungeon.Room.PYRE || room.kind == Dungeon.Room.MIRROR ? 2 : 1);
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, p.getX() + 0.5D, p.getY() + 1.0D, p.getZ() + 0.5D,
                        10, 0.3D, 0.3D, 0.3D, 0.0D);
                break;
            }
        }
        for (ServerPlayer sp : inside) {
            sp.displayClientMessage(Component.translatable("message.dusklegion.spoils"), true);
        }
    }

    /** Rune halls' marks waiting to go off: where, and the game time they burn. */
    private static final Map<Long, List<long[]>> RUNE_MARKS = new HashMap<>();

    /**
     * A rune hall, while its fight is on: every few seconds the runes under some of you (and elsewhere) light, and a
     * moment later burn. Step off a lit rune. The gate's own dead are not touched by them.
     */
    private static void runes(ServerLevel level, Dungeon d, Dungeon.Room room, List<ServerPlayer> inside, long now) {
        long key = ((long) d.id << 8) | d.rooms.indexOf(room);
        List<long[]> marks = RUNE_MARKS.computeIfAbsent(key, k -> new ArrayList<>());
        int color = d.tier.color;
        if (now % 50L == 0L) {
            List<BlockPos> at = new ArrayList<>();
            for (ServerPlayer sp : inside) {
                if (room.inside().contains(sp.position())) {
                    at.add(sp.blockPosition());
                }
            }
            for (int i = 0; i < 2 + d.tier.ordinal(); i++) {
                BlockPos p = spot(level, room);
                at.add(p);
            }
            for (BlockPos p : at) {
                com.dusklegion.boss.Telegraph.circle(level, new net.minecraft.world.phys.Vec3(p.getX() + 0.5D, room.floorY + 1.0D, p.getZ() + 0.5D),
                        1.8F, 30, color);
                marks.add(new long[]{p.asLong(), now + 30L});
            }
        }
        for (java.util.Iterator<long[]> it = marks.iterator(); it.hasNext(); ) {
            long[] m = it.next();
            if (now < m[1]) {
                continue;
            }
            it.remove();
            BlockPos p = BlockPos.of(m[0]);
            double cx = p.getX() + 0.5D, cz = p.getZ() + 0.5D;
            for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new net.minecraft.world.phys.AABB(cx - 1.8D, room.floorY, cz - 1.8D,
                    cx + 1.8D, room.floorY + 3.0D, cz + 1.8D))) {
                if (e.getPersistentData().contains(TAG) || e.distanceToSqr(cx, e.getY(), cz) > 1.8D * 1.8D) {
                    continue;
                }
                e.hurt(level.damageSources().magic(), 3.0F + d.tier.ordinal() * 1.5F);
                e.setDeltaMovement(e.getDeltaMovement().add(0.0D, 0.5D, 0.0D));
                e.hurtMarked = true;
            }
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, cx, room.floorY + 1.2D, cz, 18, 0.6D, 0.4D, 0.6D, 0.03D);
            level.sendParticles(net.minecraft.core.particles.ParticleTypes.ENCHANT, cx, room.floorY + 1.5D, cz, 20, 0.5D, 0.6D, 0.5D, 0.5D);
            level.playSound(null, p, SoundEvents.BLAZE_SHOOT, SoundSource.HOSTILE, 0.8F, 0.6F);
        }
        if (room.state != 1) {
            RUNE_MARKS.remove(key);
        }
    }

    /** A vault hall, cleared: a chest of the gate's spoils rises where its dead fell. */
    private static void vault(ServerLevel level, Dungeon d, Dungeon.Room room, List<ServerPlayer> inside) {
        BlockPos c = room.centre();
        level.setBlock(c, Blocks.CHEST.defaultBlockState(), 3);
        if (level.getBlockEntity(c) instanceof RandomizableContainerBlockEntity chest) {
            chest.setLootTable(DuskLegion.id("chests/gate_" + d.tier.id), level.random.nextLong());
        }
        level.sendParticles(DLParticles.EMBER.get(), c.getX() + 0.5D, c.getY() + 1.0D, c.getZ() + 0.5D, 40, 1.0D, 0.8D, 1.0D, 0.05D);
        level.playSound(null, c, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1.0F, 0.5F);
        for (ServerPlayer sp : inside) {
            sp.displayClientMessage(Component.translatable("message.dusklegion.vault_opens"), true);
        }
        DuskLegion.LOGGER.info("Dusk Legion: gate #{} vault opens", d.id);
    }

    /** Shrines glow while someone has yet to kneel at them; crouching by the altar kneels. */
    static void shrineAmbience(ServerLevel level, Dungeon d, List<ServerPlayer> inside) {
        for (Dungeon.Room room : d.rooms) {
            if (room.kind != Dungeon.Room.SHRINE || room.altar == null) {
                continue;
            }
            for (ServerPlayer sp : inside) {
                if (sp.isShiftKeyDown() && sp.distanceToSqr(room.altar.getX() + 0.5D, room.altar.getY(), room.altar.getZ() + 0.5D) < 2.6D * 2.6D) {
                    GateEvents.kneel(sp, d, room, false);
                }
            }
            if (room.blessed.size() < inside.size() && level.isPositionEntityTicking(room.altar)) {
                level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL, room.altar.getX() + 0.5D, room.altar.getY() + 1.6D,
                        room.altar.getZ() + 0.5D, 2, 0.4D, 0.3D, 0.4D, 0.01D);
            }
        }
    }

    private static boolean inDoorway(Dungeon.Room room, List<ServerPlayer> inside) {
        for (ServerPlayer sp : inside) {
            for (BlockPos s : room.seals) {
                if (sp.getBoundingBox().intersects(new AABB(s))) {
                    return true;
                }
            }
        }
        return false;
    }

    /** Seal the room and call up its dead (or its master). */
    private static void begin(ServerLevel level, Dungeon d, Dungeon.Room room, int index, List<ServerPlayer> inside) {
        room.state = 1;
        room.mobs.clear();
        seal(level, d, room);
        GateTier t = d.tier;
        List<String> pool = pool(d);
        int count = Math.min(10, 3 + t.ordinal() + index / 2);
        if (Omen.SWARMING.in(d.omens)) {
            count = Math.min(14, Math.round(count * 1.5F));
        }
        if (room.master) {
            count = 1 + t.ordinal() + (Omen.DREADFUL.in(d.omens) ? 2 : 0);
            Mob boss = summon(level, d, room, d.type.master, true, room.centre(), inside);
            if (boss instanceof com.dusklegion.boss.GateBoss) {
                // a true master fights alone (unless the gate is Dreadful): its moves are the fight
                count = Omen.DREADFUL.in(d.omens) ? 2 : 0;
                for (ServerPlayer sp : inside) {
                    com.dusklegion.network.DLNetwork.sendTo(sp, new com.dusklegion.network.SystemPacket(com.dusklegion.network.SystemPacket.BOSS,
                            d.type.masterName, d.type.langKey(), t.ordinal()));
                }
            }
            if (boss != null) {
                d.boss = boss.getUUID();
                room.mobs.add(boss.getUUID());
                ServerBossEvent bar = new ServerBossEvent(Component.translatable("boss.dusklegion.master", d.type.masterName,
                        Component.translatable(d.type.langKey())), color(t), BossEvent.BossBarOverlay.NOTCHED_10);
                for (ServerPlayer sp : inside) {
                    bar.addPlayer(sp);
                }
                ServerBossEvent old = BARS.put(d.id, bar);
                if (old != null) {
                    old.removeAllPlayers();
                }
            }
        }
        if (room.kind == Dungeon.Room.LIEUTENANT && !room.master) {
            // the hall's lieutenant: the toughest of the gate's kinds, named, with its own bar
            // (the gate's own: the toughest of its beasts)
            String ltId = d.type.beasts.get(0);
            double most = -1.0D;
            for (String b : d.type.beasts) {
                com.dusklegion.beast.BeastKind k = com.dusklegion.beast.BeastKind.byId(b);
                if (k != null && k.health > most) {
                    most = k.health;
                    ltId = b;
                }
            }
            Mob lt = summon(level, d, room, ltId, 2, GateHazards.safe(level, room, room.centre()), inside);
            if (lt != null) {
                room.lieutenant = lt.getUUID();
                room.mobs.add(lt.getUUID());
                count = Math.max(2, count - 2);
                ServerBossEvent bar = new ServerBossEvent(lt.getName().copy(), color(t), BossEvent.BossBarOverlay.PROGRESS);
                for (ServerPlayer sp : inside) {
                    bar.addPlayer(sp);
                }
                ServerBossEvent old = LT_BARS.put(d.id, bar);
                if (old != null) {
                    old.removeAllPlayers();
                }
            }
        }
        if (room.kind == Dungeon.Room.WATCHERS && !room.master) {
            // the gallery's stone knights step down from their plinths; a few of the gate's dead come with them
            List<BlockPos> plinths = DungeonBuilder.plinths(room);
            java.util.Collections.shuffle(plinths, new java.util.Random(d.seed ^ index));
            int n = Math.min(plinths.size(), 4 + t.ordinal());
            for (int i = 0; i < n; i++) {
                BlockPos at = plinths.get(i);
                Mob w = summon(level, d, room, "dusklegion:gate_watcher", 0, at, inside);
                if (w != null) {
                    w.setYRot(at.getZ() > room.centre().getZ() || at.getX() > room.centre().getX() ? 180.0F : 0.0F);
                    room.mobs.add(w.getUUID());
                    level.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                            Blocks.STONE_BRICKS.defaultBlockState()), at.getX() + 0.5D, at.getY() + 1.0D, at.getZ() + 0.5D, 20, 0.3D, 0.8D, 0.3D, 0.05D);
                }
            }
            count = Math.max(1, count / 3);
            for (ServerPlayer sp : inside) {
                sp.displayClientMessage(Component.translatable("message.dusklegion.watchers"), true);
            }
            DuskLegion.LOGGER.info("Dusk Legion: gate #{} room {}: the statues stir ({})", d.id, index, n);
        } else if (room.kind == Dungeon.Room.RUNES && !room.master) {
            for (ServerPlayer sp : inside) {
                sp.displayClientMessage(Component.translatable("message.dusklegion.runes"), true);
            }
            DuskLegion.LOGGER.info("Dusk Legion: gate #{} room {}: the runes wake", d.id, index);
        }
        long now = level.getGameTime();
        if (!room.master) {
            switch (room.kind) {
                case Dungeon.Room.GAUNTLET -> {
                    count = 0;
                    room.timer = now + gauntletTicks(t);
                    tell(inside, "message.dusklegion.gauntlet");
                }
                case Dungeon.Room.HOLD -> {
                    count = 0;
                    room.timer = now + holdTicks(t);
                    tell(inside, "message.dusklegion.hold");
                }
                case Dungeon.Room.SEALS -> {
                    count = 0;
                    List<Integer> o = new ArrayList<>(List.of(0, 1, 2, 3));
                    java.util.Collections.shuffle(o, new java.util.Random(d.seed ^ (index * 977L) ^ now));
                    room.order = o.stream().mapToInt(Integer::intValue).toArray();
                    room.step = 0;
                    room.timer = now + 30L;
                    for (BlockPos p : DungeonBuilder.sealPillars(room)) {
                        lamp(level, room, p, false);
                    }
                    tell(inside, "message.dusklegion.seals");
                }
                case Dungeon.Room.BALCONY -> tell(inside, "message.dusklegion.balcony");
                case Dungeon.Room.PYRE -> {
                    count = 0;
                    room.timer = now + pyreTicks(t);
                    room.step = 100;
                    room.spoiled = false;
                    tell(inside, "message.dusklegion.pyre");
                }
                case Dungeon.Room.LIGHTLESS -> {
                    room.step = 0;
                    room.order = new int[4];
                    for (BlockPos p : DungeonBuilder.braziers(room)) {
                        brazier(level, p, room, false);
                    }
                    tell(inside, "message.dusklegion.lightless");
                }
                case Dungeon.Room.MIRROR -> {
                    // the gate shows you your own legion: shadows of the kinds you have out, turned against you
                    List<String> kinds = new ArrayList<>();
                    for (ServerPlayer sp : inside) {
                        for (com.dusklegion.data.LegionRecord lr : com.dusklegion.data.DuskData.profile(sp.server, sp.getUUID()).legion) {
                            if (lr.deployed && !kinds.contains(lr.type) && EntityType.byString(lr.type).isPresent()) {
                                kinds.add(lr.type);
                            }
                        }
                    }
                    if (!kinds.isEmpty()) {
                        java.util.Collections.shuffle(kinds, new java.util.Random(now));
                        int n = Math.min(kinds.size() + 1, 3 + t.ordinal());
                        for (int k = 0; k < n; k++) {
                            BlockPos at = spot(level, room);
                            Mob m = summon(level, d, room, kinds.get(k % kinds.size()), false, at, inside);
                            if (m != null) {
                                room.mobs.add(m.getUUID());
                                m.getPersistentData().putBoolean("dusklegion_reflection", true);
                                m.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.GLOWING, 100000, 0, false, false));
                                m.setCustomName(Component.translatable("role.dusklegion.reflection", m.getType().getDescription()));
                                m.setCustomNameVisible(true);
                                level.sendParticles(ParticleTypes.REVERSE_PORTAL, m.getX(), m.getY() + m.getBbHeight() * 0.5D, m.getZ(), 30,
                                        m.getBbWidth() * 0.5D, m.getBbHeight() * 0.4D, m.getBbWidth() * 0.5D, 0.05D);
                            }
                        }
                        count = Math.max(0, count / 2);
                    }
                    tell(inside, "message.dusklegion.mirror");
                }
                case Dungeon.Room.TREASURE -> count = 2 + t.ordinal();
                default -> {
                }
            }
        }
        if (room.master) {
            for (int i = 0; i < count; i++) {
                BlockPos at = spot(level, room);
                Mob m = summon(level, d, room, pool.get(level.random.nextInt(pool.size())), false, at, inside);
                if (m != null) {
                    room.mobs.add(m.getUUID());
                }
            }
        } else if (count > 0) {
            // they come in waves, up from the far side of the hall, each place marked on the floor a breath before
            int waves = count >= 9 ? 3 : count >= 5 ? 2 : 1;
            room.waveSize = (count + waves - 1) / waves;
            room.pending = count;
            emerge(level, d, room, index, inside, now);
        }
        level.playSound(null, room.centre(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.6F);
        if (room.master) {
            level.playSound(null, room.centre(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.5F, 0.6F + t.ordinal() * 0.1F);
        }
        List<long[]> rising = EMERGING.get(key(d, index));
        String kind = switch (room.kind) {
            case Dungeon.Room.GAUNTLET -> ", the gauntlet";
            case Dungeon.Room.HOLD -> ", a hall to hold";
            case Dungeon.Room.BALCONY -> ", archers above";
            case Dungeon.Room.SEALS -> ", the seals";
            case Dungeon.Room.PYRE -> ", the pyre";
            case Dungeon.Room.MIRROR -> ", the mirror hall";
            case Dungeon.Room.LIGHTLESS -> ", the lightless hall";
            case Dungeon.Room.TREASURE -> ", a guarded treasure room";
            default -> "";
        };
        DuskLegion.LOGGER.info("Dusk Legion: gate #{} room {} wakes ({} foes{})", d.id, index,
                room.mobs.size() + room.pending + (rising == null ? 0 : rising.size()),
                room.master ? ", the master" : room.lieutenant != null ? ", a lieutenant" : kind);
        Gates.syncAll(level.getServer());
    }

    @Nullable
    private static Mob summon(ServerLevel level, Dungeon d, Dungeon.Room room, String id, boolean master, BlockPos at, List<ServerPlayer> inside) {
        return summon(level, d, room, id, master ? 1 : 0, at, inside);
    }

    /** Role 0: one of a hall's dead; 1: the gate's master; 2: a hall's lieutenant. */
    @Nullable
    private static Mob summon(ServerLevel level, Dungeon d, Dungeon.Room room, String id, int role, BlockPos at, List<ServerPlayer> inside) {
        boolean master = role == 1;
        EntityType<?> type = EntityType.byString(id).orElse(null);
        Entity e = type == null ? null : type.create(level);
        if (!(e instanceof Mob m)) {
            if (e != null) {
                e.discard();
            }
            return null;
        }
        m.moveTo(at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, level.random.nextFloat() * 360.0F, 0.0F);
        try {
            m.finalizeSpawn(level, level.getCurrentDifficultyAt(at), MobSpawnType.MOB_SUMMONED, null, null);
        } catch (RuntimeException ignored) {
        }
        m.setPersistenceRequired();
        m.getPersistentData().putInt(TAG, d.id);
        int tier = d.tier.ordinal();
        if (master) {
            m.getPersistentData().putBoolean(MASTER, true);
            m.setCustomName(Component.literal(d.type.masterName));
            if (m instanceof com.dusklegion.boss.GateBoss gb) {
                gb.setSkin(d.type.skin);
                // a master fights at its gate's rank, whatever body it wears
                float[] dmg = {6.0F, 8.0F, 9.0F, 9.5F, 12.0F}, arm = {10.0F, 6.0F, 8.0F, 6.0F, 12.0F};
                boost(m, Attributes.ATTACK_DAMAGE, RANK_DMG, dmg[tier] - m.getAttributeBaseValue(Attributes.ATTACK_DAMAGE), AttributeModifier.Operation.ADDITION);
                boost(m, Attributes.ARMOR, RANK_ARM, arm[tier] - m.getAttributeBaseValue(Attributes.ARMOR), AttributeModifier.Operation.ADDITION);
            }
            boost(m, Attributes.MAX_HEALTH, HP_ID, d.tier.bossHealth - (float) m.getAttributeBaseValue(Attributes.MAX_HEALTH),
                    AttributeModifier.Operation.ADDITION);
            boost(m, Attributes.ATTACK_DAMAGE, DMG_ID, 0.3D + tier * 0.15D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        } else if (role == 2) {
            m.getPersistentData().putBoolean(LIEUTENANT, true);
            String name = LIEUTENANTS[level.random.nextInt(LIEUTENANTS.length)];
            m.setCustomName(Component.literal(Character.toUpperCase(name.charAt(0)) + name.substring(1)).withStyle(st -> st.withColor(d.tier.color)));
            m.setCustomNameVisible(true);
            boost(m, Attributes.MAX_HEALTH, HP_ID, 2.0D + tier * 0.4D, AttributeModifier.Operation.MULTIPLY_TOTAL);
            boost(m, Attributes.ATTACK_DAMAGE, DMG_ID, 0.3D + tier * 0.15D, AttributeModifier.Operation.MULTIPLY_TOTAL);
            boost(m, Attributes.KNOCKBACK_RESISTANCE, OMEN_TGH, 0.6D, AttributeModifier.Operation.ADDITION);
        } else {
            boost(m, Attributes.MAX_HEALTH, HP_ID, tier * 0.2D, AttributeModifier.Operation.MULTIPLY_TOTAL);
            boost(m, Attributes.ATTACK_DAMAGE, DMG_ID, tier * 0.12D, AttributeModifier.Operation.MULTIPLY_TOTAL);
            if (room.kind != Dungeon.Room.MIRROR) {
                GateRoles.assign(m, d.tier, level.random);
            }
        }
        // the gate's omens
        if (Omen.FRENZIED.in(d.omens)) {
            boost(m, Attributes.MOVEMENT_SPEED, OMEN_SPD, 0.25D, AttributeModifier.Operation.MULTIPLY_TOTAL);
            boost(m, Attributes.ATTACK_DAMAGE, OMEN_DMG, 0.2D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        }
        if (Omen.IRONCLAD.in(d.omens)) {
            boost(m, Attributes.ARMOR, OMEN_ARM, 8.0D, AttributeModifier.Operation.ADDITION);
            boost(m, Attributes.ARMOR_TOUGHNESS, OMEN_TGH, 3.0D, AttributeModifier.Operation.ADDITION);
        }
        if (Omen.SWARMING.in(d.omens) && role == 0) {
            boost(m, Attributes.MAX_HEALTH, OMEN_HP, -0.25D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        }
        if (Omen.DREADFUL.in(d.omens) && master) {
            boost(m, Attributes.MAX_HEALTH, OMEN_HP, 0.5D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        }
        m.setHealth(m.getMaxHealth());
        level.addFreshEntity(m);
        level.sendParticles(DLParticles.ASH.get(), m.getX(), m.getY() + m.getBbHeight() * 0.5D, m.getZ(), 24, m.getBbWidth() * 0.4D,
                m.getBbHeight() * 0.4D, m.getBbWidth() * 0.4D, 0.03D);
        ServerPlayer near = null;
        for (ServerPlayer sp : inside) {
            if (near == null || sp.distanceToSqr(m) < near.distanceToSqr(m)) {
                near = sp;
            }
        }
        if (near != null) {
            m.setTarget(near);
        }
        return m;
    }

    private static void boost(Mob m, net.minecraft.world.entity.ai.attributes.Attribute attr, UUID id, double amount, AttributeModifier.Operation op) {
        AttributeInstance a = m.getAttribute(attr);
        if (a != null && amount != 0.0D) {
            a.removeModifier(id);
            a.addPermanentModifier(new AttributeModifier(id, "dusklegion gate", amount, op));
        }
    }

    /** Was this a gate's master? */
    public static boolean isMaster(Entity e) {
        return e.getPersistentData().getBoolean(MASTER);
    }

    /** Take a dungeon's strength and marks off a creature (its echo stands up as the ordinary creature it was). */
    public static void strip(LivingEntity e) {
        boolean gate = e.getPersistentData().contains(TAG) && !e.getPersistentData().getBoolean(MASTER);
        e.getPersistentData().remove(TAG);
        e.getPersistentData().remove(MASTER);
        for (net.minecraft.world.entity.ai.attributes.Attribute attr : new net.minecraft.world.entity.ai.attributes.Attribute[]{Attributes.MAX_HEALTH,
                Attributes.ATTACK_DAMAGE, Attributes.MOVEMENT_SPEED, Attributes.ARMOR, Attributes.ARMOR_TOUGHNESS, Attributes.KNOCKBACK_RESISTANCE}) {
            AttributeInstance a = e.getAttribute(attr);
            if (a != null) {
                for (UUID id : ALL_MODS) {
                    a.removeModifier(id);
                }
            }
        }
        if (gate && e.hasCustomName() && e.isCustomNameVisible()) {
            e.setCustomName(null); // a lieutenant's title stays with the gate
            e.setCustomNameVisible(false);
        }
    }

    /**
     * A free floor spot in the room, away from its doorways: somewhere to stand (a cavern's floor rises and falls, an
     * island hall's is mostly drop).
     */
    private static BlockPos spot(ServerLevel level, Dungeon.Room room) {
        for (int tries = 0; tries < 30; tries++) {
            int x = room.minX + 1 + level.random.nextInt(Math.max(1, room.maxX - room.minX - 1));
            int z = room.minZ + 1 + level.random.nextInt(Math.max(1, room.maxZ - room.minZ - 1));
            boolean nearDoor = false;
            for (BlockPos s : room.seals) {
                if (Math.abs(s.getX() - x) + Math.abs(s.getZ() - z) < 4) {
                    nearDoor = true;
                    break;
                }
            }
            if (nearDoor) {
                continue;
            }
            for (int y = room.floorY + 1; y <= room.floorY + 3; y++) {
                BlockPos p = new BlockPos(x, y, z);
                if (GateHazards.standable(level, p)) {
                    return p;
                }
            }
        }
        return GateHazards.safe(level, room, room.centre());
    }

    /** A creature called up by one of a hall's own (a warden's thralls): it belongs to that hall's fight too. */
    public static void adopt(ServerLevel level, Mob parent, Mob child) {
        if (!parent.getPersistentData().contains(TAG)) {
            return;
        }
        int id = parent.getPersistentData().getInt(TAG);
        Dungeon d = DungeonData.get(level.getServer()).byId(id);
        if (d == null) {
            return;
        }
        for (Dungeon.Room r : d.rooms) {
            if (r.mobs.contains(parent.getUUID())) {
                r.mobs.add(child.getUUID());
                child.getPersistentData().putInt(TAG, id);
                child.setPersistenceRequired();
                return;
            }
        }
    }

    private static void seal(ServerLevel level, Dungeon d, Dungeon.Room room) {
        for (BlockPos p : room.seals) {
            level.setBlock(p, DungeonBuilder.seal(d.tier), 2);
        }
    }

    private static void unseal(ServerLevel level, Dungeon.Room room) {
        for (BlockPos p : room.seals) {
            level.setBlock(p, Blocks.AIR.defaultBlockState(), 2);
            level.sendParticles(DLParticles.ASH.get(), p.getX() + 0.5D, p.getY() + 0.5D, p.getZ() + 0.5D, 4, 0.3D, 0.3D, 0.3D, 0.01D);
        }
    }

    /** The master falls: spoils, a way out, experience for everyone inside, and the gate's last few minutes. */
    private static void finish(ServerLevel level, Dungeon d, Dungeon.Room room, List<ServerPlayer> inside, long now) {
        room.state = 2;
        d.cleared = true;
        for (UUID u : room.mobs) {
            Entity e = level.getEntity(u);
            if (e != null && e.isAlive() && !(e instanceof ServerPlayer)) {
                level.sendParticles(DLParticles.ASH.get(), e.getX(), e.getY() + 1.0D, e.getZ(), 20, 0.4D, 0.6D, 0.4D, 0.03D);
                e.discard();
            }
        }
        unseal(level, room);
        ServerBossEvent bar = BARS.remove(d.id);
        if (bar != null) {
            bar.removeAllPlayers();
        }
        BlockPos c = room.centre();
        level.setBlock(c, Blocks.CHEST.defaultBlockState(), 3);
        BlockEntity be = level.getBlockEntity(c);
        if (be instanceof RandomizableContainerBlockEntity chest) {
            chest.setLootTable(DuskLegion.id("chests/gate_" + d.tier.id), level.random.nextLong());
        }
        GateEntity exit = DLEntities.GATE.get().create(level);
        if (exit != null) {
            exit.gateId = d.id;
            exit.setTier(d.tier);
            exit.setExit(true);
            exit.setCleared(true);
            exit.moveTo(c.getX() + 0.5D, c.getY(), c.getZ() + 4.5D, 0.0F, 0.0F);
            level.addFreshEntity(exit);
        }
        if (Omen.GILDED.in(d.omens)) {
            BlockPos c2 = c.east(2);
            level.setBlock(c2, Blocks.CHEST.defaultBlockState(), 3);
            if (level.getBlockEntity(c2) instanceof RandomizableContainerBlockEntity chest2) {
                chest2.setLootTable(DuskLegion.id("chests/gate_" + d.tier.id), level.random.nextLong());
            }
        }
        level.sendParticles(DLParticles.EMBER.get(), c.getX() + 0.5D, c.getY() + 1.0D, c.getZ() + 0.5D, 120, 3.0D, 1.5D, 3.0D, 0.08D);
        level.playSound(null, c, SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, SoundSource.PLAYERS, 0.8F, 1.0F);
        d.openUntil = Math.min(d.openUntil, now + 3600L);
        long xp = Omen.GILDED.in(d.omens) ? d.tier.xp * 3 / 2 : d.tier.xp;
        for (ServerPlayer sp : inside) {
            Ascension.giveXp(sp, xp);
            com.dusklegion.compat.TycoonBridge.payBounty(sp, BOUNTY[d.tier.ordinal()] * (Omen.GILDED.in(d.omens) ? 1.5D : 1.0D),
                    d.type.masterName);
            DLNetwork.sendTo(sp, new EventPacket(EventPacket.GATE_CLEAR, d.tier.ordinal(), (int) xp, 3.0F, d.type.masterName));
            com.dusklegion.progress.Awards.award(sp, "gate_cleared");
            String[] tiers = {null, "gate_amber", "gate_crimson", "gate_violet", "gate_black"};
            if (tiers[d.tier.ordinal()] != null) {
                com.dusklegion.progress.Awards.award(sp, tiers[d.tier.ordinal()]);
            }
            recordKind(sp, d, xp);
            temper(sp, d);
            com.dusklegion.progress.DailyQuest.count(sp, com.dusklegion.progress.QuestDef.Kind.GATE_CLEAR, d.tier.ordinal(), 1);
        }
        DuskLegion.LOGGER.info("Dusk Legion: the {} gate #{} is cleared; it closes in three minutes", d.tier.id, d.id);
        Gates.syncAll(level.getServer());
    }

    /** Kills' worth each shadow out with its caller gains when a gate is cleared, by the gate's rank. */
    static final int[] TEMPER = {2, 4, 6, 8, 10};

    /**
     * The gate record: the first time a hunter sees a kind of gate's master fall, the System records it (so many of the
     * twenty-five) and the clear is worth its experience twice; five, ten and all twenty-five kinds are milestones.
     */
    private static void recordKind(ServerPlayer sp, Dungeon d, long xp) {
        com.dusklegion.data.Profile p = com.dusklegion.data.DuskData.profile(sp.server, sp.getUUID());
        int bit = 1 << d.type.ordinal();
        if ((p.gateKinds & bit) != 0) {
            return;
        }
        p.gateKinds |= bit;
        int count = Integer.bitCount(p.gateKinds), all = GateType.values().length;
        Ascension.giveXp(sp, xp);
        DLNetwork.sendTo(sp, new com.dusklegion.network.SystemPacket(com.dusklegion.network.SystemPacket.RECORD, d.type.id,
                count + "," + all, d.tier.ordinal()));
        for (int m : new int[]{5, 10, 25}) {
            if (count >= Math.min(m, all)) {
                com.dusklegion.progress.Awards.award(sp, "gate_record_" + m);
            }
        }
        com.dusklegion.data.DuskData.dirty(sp.server);
        DuskLegion.LOGGER.info("Dusk Legion: {} records the {} gate ({} of {} kinds)", sp.getScoreboardName(), d.type.id, count, all);
    }

    /** Shadows out with their caller when a gate falls come away tempered: kills' worth toward their next rank. */
    private static void temper(ServerPlayer sp, Dungeon d) {
        com.dusklegion.data.Profile p = com.dusklegion.data.DuskData.profile(sp.server, sp.getUUID());
        int worth = TEMPER[d.tier.ordinal()], n = 0;
        for (com.dusklegion.data.LegionRecord r : p.legion) {
            if (!r.deployed || r.entity == null || r.rank >= com.dusklegion.data.Progression.RANKS.length - 1) {
                continue;
            }
            Entity e = com.dusklegion.shadow.Shadows.find(sp.server, r.entity);
            if (e == null || !e.isAlive()) {
                continue;
            }
            r.kills += worth;
            com.dusklegion.shadow.ShadowEvents.checkRank(e, r);
            n++;
        }
        if (n > 0) {
            sp.displayClientMessage(Component.translatable("message.dusklegion.tempered", n, worth).withStyle(st -> st.withColor(0x9FD8FF)), false);
            com.dusklegion.data.DuskData.dirty(sp.server);
            Ascension.syncLegion(sp);
            DuskLegion.LOGGER.info("Dusk Legion: {}'s {} shadows come away from the gate tempered (+{} kills each)", sp.getScoreboardName(), n, worth);
        }
    }

    /** No one inside for a while: half-fought rooms let their dead go and wait to be tried again. */
    /** For the admin command: put one hall back as it was before it woke (its dead gone, its bars up). */
    public static void rearm(ServerLevel level, Dungeon d, int index) {
        Dungeon.Room room = d.rooms.get(index);
        for (UUID u : room.mobs) {
            Entity e = level.getEntity(u);
            if (e != null) {
                e.discard();
            }
        }
        room.mobs.clear();
        room.state = 0;
        room.lieutenant = null;
        room.pending = 0;
        room.step = 0;
        EMERGING.remove(key(d, index));
        BLADES.remove(key(d, index));
        unseal(level, room);
    }

    private static void reset(ServerLevel level, Dungeon d) {
        GateHazards.forget(d.id);
        for (Dungeon.Room room : d.rooms) {
            if (room.state == 1) {
                for (UUID u : room.mobs) {
                    Entity e = level.getEntity(u);
                    if (e != null) {
                        e.discard();
                    }
                }
                room.mobs.clear();
                room.state = 0;
                room.lieutenant = null;
                room.pending = 0;
                room.step = 0;
                int idx = d.rooms.indexOf(room);
                EMERGING.remove(key(d, idx));
                BLADES.remove(key(d, idx));
                unseal(level, room);
                ServerBossEvent lb = LT_BARS.remove(d.id);
                if (lb != null) {
                    lb.removeAllPlayers();
                }
                if (room.master) {
                    d.boss = null;
                    ServerBossEvent bar = BARS.remove(d.id);
                    if (bar != null) {
                        bar.removeAllPlayers();
                    }
                }
            }
        }
    }

    /** The gate closed: what was left inside is gone with it. */
    static void end(ServerLevel level, Dungeon d) {
        for (Dungeon.Room room : d.rooms) {
            for (UUID u : room.mobs) {
                Entity e = level.getEntity(u);
                if (e != null) {
                    e.discard();
                }
            }
            room.mobs.clear();
        }
        ServerBossEvent bar = BARS.remove(d.id);
        if (bar != null) {
            bar.removeAllPlayers();
        }
        ServerBossEvent lb = LT_BARS.remove(d.id);
        if (lb != null) {
            lb.removeAllPlayers();
        }
    }

    private static BossEvent.BossBarColor color(GateTier t) {
        return switch (t) {
            case PALE -> BossEvent.BossBarColor.WHITE;
            case AMBER -> BossEvent.BossBarColor.YELLOW;
            case CRIMSON -> BossEvent.BossBarColor.RED;
            case VIOLET -> BossEvent.BossBarColor.PINK;
            case BLACK -> BossEvent.BossBarColor.PURPLE;
        };
    }
}
