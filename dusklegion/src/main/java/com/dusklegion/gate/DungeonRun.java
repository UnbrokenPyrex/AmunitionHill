package com.dusklegion.gate;

import com.dusklegion.DuskLegion;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.EventPacket;
import com.dusklegion.progress.Ascension;
import com.dusklegion.registry.DLEntities;
import com.dusklegion.registry.DLParticles;
import net.minecraft.core.BlockPos;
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
    private static final UUID HP_ID = UUID.fromString("9c1d6e2a-4b3f-4e8a-a1c2-7d6e5f4a3b2c");
    private static final UUID DMG_ID = UUID.fromString("1f2e3d4c-5b6a-4978-8c9d-0e1f2a3b4c5d");
    private static final UUID OMEN_HP = UUID.fromString("5a7c1e3b-2d4f-4b6a-9e8d-1c2b3a4f5e6d");
    private static final UUID OMEN_DMG = UUID.fromString("6b8d2f4c-3e5a-4c7b-8f9e-2d3c4b5a6f7e");
    private static final UUID OMEN_SPD = UUID.fromString("7c9e3a5d-4f6b-4d8c-9a0f-3e4d5c6b7a8f");
    private static final UUID OMEN_ARM = UUID.fromString("8d0f4b6e-5a7c-4e9d-8b1a-4f5e6d7c8b9a");
    private static final UUID OMEN_TGH = UUID.fromString("9e1a5c7f-6b8d-4f0e-9c2b-5a6f7e8d9c0b");
    private static final UUID[] ALL_MODS = {HP_ID, DMG_ID, OMEN_HP, OMEN_DMG, OMEN_SPD, OMEN_ARM, OMEN_TGH};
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
        for (int i = 0; i < d.rooms.size(); i++) {
            Dungeon.Room room = d.rooms.get(i);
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
                    // the dead of a sealed room do not wander off through walls or get stuck: back inside if they slip out
                    if (!room.inside().inflate(2.0D).contains(le.position()) && e instanceof Mob m) {
                        BlockPos c = room.centre();
                        m.teleportTo(c.getX() + 0.5D, c.getY(), c.getZ() + 0.5D);
                    }
                }
            }
            if (room.kind == Dungeon.Room.RUNES && !room.master) {
                runes(level, d, room, inside, now);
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
                        for (ServerPlayer sp : inside) {
                            Ascension.giveXp(sp, d.tier.xp / 5);
                            sp.displayClientMessage(Component.translatable("message.dusklegion.lieutenant_falls", d.tier.xp / 5), true);
                        }
                        level.playSound(null, room.centre(), SoundEvents.WITHER_SKELETON_DEATH, SoundSource.HOSTILE, 1.0F, 0.6F);
                        DuskLegion.LOGGER.info("Dusk Legion: gate #{} lieutenant falls", d.id);
                    }
                }
            }
            if (!room.master && alive == 0) {
                room.state = 2;
                unseal(level, room);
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
        List<String> pool = new ArrayList<>(t.mobs);
        for (String extra : t.extraMobs) {
            if (EntityType.byString(extra).isPresent()) {
                pool.add(extra);
                pool.add(extra);
            }
        }
        int count = Math.min(10, 3 + t.ordinal() + index / 2);
        if (Omen.SWARMING.in(d.omens)) {
            count = Math.min(14, Math.round(count * 1.5F));
        }
        if (room.master) {
            count = 1 + t.ordinal() + (Omen.DREADFUL.in(d.omens) ? 2 : 0);
            String bossId = t.boss;
            List<String> alts = new ArrayList<>();
            for (String a : t.altBosses) {
                if (EntityType.byString(a).isPresent()) {
                    alts.add(a);
                }
            }
            if (!alts.isEmpty() && level.random.nextBoolean()) {
                bossId = alts.get(level.random.nextInt(alts.size()));
            }
            Mob boss = summon(level, d, room, bossId, true, room.centre(), inside);
            if (boss instanceof com.dusklegion.boss.GateBoss) {
                // a true master fights alone (unless the gate is Dreadful): its moves are the fight
                count = Omen.DREADFUL.in(d.omens) ? 2 : 0;
                for (ServerPlayer sp : inside) {
                    com.dusklegion.network.DLNetwork.sendTo(sp, new com.dusklegion.network.SystemPacket(com.dusklegion.network.SystemPacket.BOSS,
                            t.bossName, "gate.dusklegion." + t.id, t.ordinal()));
                }
            }
            if (boss != null) {
                d.boss = boss.getUUID();
                room.mobs.add(boss.getUUID());
                ServerBossEvent bar = new ServerBossEvent(Component.translatable("boss.dusklegion.master", t.bossName,
                        Component.translatable("gate.dusklegion." + t.id)), color(t), BossEvent.BossBarOverlay.NOTCHED_10);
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
            String ltId = switch (t) {
                case PALE -> "minecraft:husk";
                case AMBER -> "minecraft:vindicator";
                case CRIMSON -> "minecraft:wither_skeleton";
                case VIOLET -> "minecraft:evoker";
                case BLACK -> EntityType.byString("tacztycoon:juggernaut").isPresent() ? "tacztycoon:juggernaut" : "minecraft:piglin_brute";
            };
            Mob lt = summon(level, d, room, ltId, 2, room.centre(), inside);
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
        for (int i = 0; i < count; i++) {
            BlockPos at = spot(level, room);
            Mob m = summon(level, d, room, pool.get(level.random.nextInt(pool.size())), false, at, inside);
            if (m != null) {
                room.mobs.add(m.getUUID());
            }
        }
        level.playSound(null, room.centre(), SoundEvents.IRON_DOOR_CLOSE, SoundSource.BLOCKS, 1.0F, 0.6F);
        if (room.master) {
            level.playSound(null, room.centre(), SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.5F, 0.6F + t.ordinal() * 0.1F);
        }
        DuskLegion.LOGGER.info("Dusk Legion: gate #{} room {} wakes ({} foes{})", d.id, index, room.mobs.size(),
                room.master ? ", the master" : room.lieutenant != null ? ", a lieutenant" : "");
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
            m.setCustomName(Component.literal(d.tier.bossName));
            boost(m, Attributes.MAX_HEALTH, HP_ID, d.tier.bossHealth - (float) m.getAttributeBaseValue(Attributes.MAX_HEALTH),
                    AttributeModifier.Operation.ADDITION);
            boost(m, Attributes.ATTACK_DAMAGE, DMG_ID, 0.3D + tier * 0.15D, AttributeModifier.Operation.MULTIPLY_TOTAL);
        } else if (role == 2) {
            String name = LIEUTENANTS[level.random.nextInt(LIEUTENANTS.length)];
            m.setCustomName(Component.literal(Character.toUpperCase(name.charAt(0)) + name.substring(1)).withStyle(st -> st.withColor(d.tier.color)));
            m.setCustomNameVisible(true);
            boost(m, Attributes.MAX_HEALTH, HP_ID, 2.0D + tier * 0.4D, AttributeModifier.Operation.MULTIPLY_TOTAL);
            boost(m, Attributes.ATTACK_DAMAGE, DMG_ID, 0.3D + tier * 0.15D, AttributeModifier.Operation.MULTIPLY_TOTAL);
            boost(m, Attributes.KNOCKBACK_RESISTANCE, OMEN_TGH, 0.6D, AttributeModifier.Operation.ADDITION);
        } else {
            boost(m, Attributes.MAX_HEALTH, HP_ID, tier * 0.2D, AttributeModifier.Operation.MULTIPLY_TOTAL);
            boost(m, Attributes.ATTACK_DAMAGE, DMG_ID, tier * 0.12D, AttributeModifier.Operation.MULTIPLY_TOTAL);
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

    /** A free floor spot in the room, away from its doorways. */
    private static BlockPos spot(ServerLevel level, Dungeon.Room room) {
        for (int tries = 0; tries < 20; tries++) {
            int x = room.minX + 1 + level.random.nextInt(Math.max(1, room.maxX - room.minX - 1));
            int z = room.minZ + 1 + level.random.nextInt(Math.max(1, room.maxZ - room.minZ - 1));
            BlockPos p = new BlockPos(x, room.floorY + 1, z);
            boolean nearDoor = false;
            for (BlockPos s : room.seals) {
                if (Math.abs(s.getX() - x) + Math.abs(s.getZ() - z) < 4) {
                    nearDoor = true;
                    break;
                }
            }
            if (!nearDoor && level.getBlockState(p).isAir() && level.getBlockState(p.above()).isAir()) {
                return p;
            }
        }
        return room.centre();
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
            DLNetwork.sendTo(sp, new EventPacket(EventPacket.GATE_CLEAR, d.tier.ordinal(), (int) xp, 3.0F, d.tier.bossName));
            com.dusklegion.progress.Awards.award(sp, "gate_cleared");
            if (d.tier == GateTier.BLACK) {
                com.dusklegion.progress.Awards.award(sp, "gate_black");
            }
        }
        DuskLegion.LOGGER.info("Dusk Legion: the {} gate #{} is cleared; it closes in three minutes", d.tier.id, d.id);
        Gates.syncAll(level.getServer());
    }

    /** No one inside for a while: half-fought rooms let their dead go and wait to be tried again. */
    private static void reset(ServerLevel level, Dungeon d) {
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
