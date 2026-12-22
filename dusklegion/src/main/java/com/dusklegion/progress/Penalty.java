package com.dusklegion.progress;

import com.dusklegion.DuskLegion;
import com.dusklegion.boss.Telegraph;
import com.dusklegion.gate.Gates;
import com.dusklegion.network.DLNetwork;
import com.dusklegion.network.SystemPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerBossEvent;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.BossEvent;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * The Penalty Zone, the Sands of Penance: let a daily quest run out and the System takes you there, to a ring of sand
 * under a dead sky, to survive two minutes. The sand-dead come over the walls in waves, and the ground under you
 * marks itself and bursts with burrowers. Live, and you are set back down where you were. Fall, and you wake at your
 * bed like any death. Leaving the game in there sets you back down too (the penalty is simply over).
 */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID)
public final class Penalty {
    public static final int SECONDS = 120;
    private static final BlockPos CENTRE = new BlockPos(0, 64, -8000);
    private static final int RADIUS = 22;
    private static final String RETURN = "dusklegion_penalty_return";
    private static final String MOB = "dusklegion_penalty";
    private static final Map<UUID, Run> RUNS = new HashMap<>();

    private Penalty() {
    }

    private static final class Run {
        long until;
        final List<UUID> mobs = new ArrayList<>();
        final List<long[]> burrows = new ArrayList<>();
        ServerBossEvent bar;
    }

    public static boolean inZone(ServerPlayer sp) {
        return RUNS.containsKey(sp.getUUID());
    }

    /** Take a player to the Sands of Penance. False if there is no dungeon dimension to take them to. */
    public static boolean send(ServerPlayer sp) {
        ServerLevel dun = Gates.dungeonLevel(sp.server);
        if (dun == null || inZone(sp) || Gates.isDungeon(sp.level())) {
            return false;
        }
        build(dun);
        CompoundTag back = new CompoundTag();
        back.putString("Dim", sp.level().dimension().location().toString());
        back.putDouble("X", sp.getX());
        back.putDouble("Y", sp.getY());
        back.putDouble("Z", sp.getZ());
        back.putFloat("Yaw", sp.getYRot());
        sp.getPersistentData().put(RETURN, back);
        Run run = new Run();
        long now = sp.server.overworld().getGameTime();
        run.until = now + SECONDS * 20L;
        run.bar = new ServerBossEvent(Component.translatable("system.dusklegion.penalty_zone_bar"), BossEvent.BossBarColor.RED,
                BossEvent.BossBarOverlay.NOTCHED_10);
        run.bar.addPlayer(sp);
        RUNS.put(sp.getUUID(), run);
        sp.teleportTo(dun, CENTRE.getX() + 0.5D, CENTRE.getY(), CENTRE.getZ() + 0.5D, sp.getYRot(), 0.0F);
        sp.fallDistance = 0.0F;
        DLNetwork.sendTo(sp, new SystemPacket(SystemPacket.PENALTY_ZONE, "", "", SECONDS));
        dun.playSound(null, CENTRE, SoundEvents.WITHER_SPAWN, SoundSource.HOSTILE, 0.6F, 0.5F);
        DuskLegion.LOGGER.info("Dusk Legion: {} is taken to the penalty zone", sp.getName().getString());
        return true;
    }

    /** The arena, once: a ring of sand walled in sandstone, bones and dead brush, lit from the walls. */
    private static void build(ServerLevel dun) {
        if (dun.getBlockState(CENTRE.below(2)).is(Blocks.CHISELED_SANDSTONE)) {
            return;
        }
        BlockState wall = Blocks.SMOOTH_SANDSTONE.defaultBlockState(), cut = Blocks.CUT_SANDSTONE.defaultBlockState();
        java.util.Random r = new java.util.Random(8000L);
        for (int dx = -RADIUS - 2; dx <= RADIUS + 2; dx++) {
            for (int dz = -RADIUS - 2; dz <= RADIUS + 2; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > RADIUS + 2.5D) {
                    continue;
                }
                int x = CENTRE.getX() + dx, z = CENTRE.getZ() + dz, y0 = CENTRE.getY();
                set(dun, x, y0 - 3, z, Blocks.SANDSTONE.defaultBlockState());
                set(dun, x, y0 - 2, z, d < 1.0D ? Blocks.CHISELED_SANDSTONE.defaultBlockState() : Blocks.SANDSTONE.defaultBlockState());
                set(dun, x, y0 - 1, z, r.nextInt(9) == 0 ? Blocks.RED_SAND.defaultBlockState() : Blocks.SAND.defaultBlockState());
                boolean isWall = d > RADIUS;
                for (int y = y0; y <= y0 + 9; y++) {
                    BlockState st = Blocks.AIR.defaultBlockState();
                    if (isWall) {
                        st = y == y0 + 9 ? cut : (y == y0 + 4 && (dx * 7 + dz * 3) % 11 == 0 ? Blocks.GLOWSTONE.defaultBlockState() : wall);
                    }
                    set(dun, x, y, z, st);
                }
                if (!isWall && d > 3.0D && r.nextInt(40) == 0) {
                    set(dun, x, y0, z, r.nextBoolean() ? Blocks.DEAD_BUSH.defaultBlockState() : Blocks.BONE_BLOCK.defaultBlockState());
                }
            }
        }
        // posts with lanterns round the middle
        for (int k = 0; k < 6; k++) {
            double ang = k * Math.PI / 3.0D;
            int x = CENTRE.getX() + (int) Math.round(Math.cos(ang) * 12.0D), z = CENTRE.getZ() + (int) Math.round(Math.sin(ang) * 12.0D);
            set(dun, x, CENTRE.getY(), z, Blocks.CUT_SANDSTONE.defaultBlockState());
            set(dun, x, CENTRE.getY() + 1, z, Blocks.CUT_SANDSTONE.defaultBlockState());
            set(dun, x, CENTRE.getY() + 2, z, Blocks.LANTERN.defaultBlockState());
        }
        DuskLegion.LOGGER.info("Dusk Legion: built the penalty zone");
    }

    private static void set(ServerLevel l, int x, int y, int z, BlockState st) {
        l.setBlock(new BlockPos(x, y, z), st, 2 | 16);
    }

    @SubscribeEvent
    public static void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || RUNS.isEmpty()) {
            return;
        }
        MinecraftServer server = event.getServer();
        ServerLevel dun = Gates.dungeonLevel(server);
        long now = server.overworld().getGameTime();
        for (Iterator<Map.Entry<UUID, Run>> it = RUNS.entrySet().iterator(); it.hasNext(); ) {
            Map.Entry<UUID, Run> en = it.next();
            ServerPlayer sp = server.getPlayerList().getPlayer(en.getKey());
            Run run = en.getValue();
            if (sp == null || dun == null || sp.level() != dun) {
                // gone (logged out, or moved out by a command): the penalty is simply over
                clear(server, run);
                it.remove();
                if (sp != null) {
                    sp.getPersistentData().remove(RETURN);
                }
                continue;
            }
            run.bar.setProgress(Math.max(0.0F, (run.until - now) / (SECONDS * 20.0F)));
            if (now >= run.until) {
                clear(server, run);
                it.remove();
                home(sp);
                DLNetwork.sendTo(sp, new SystemPacket(SystemPacket.PENALTY_DONE, "", "", 0));
                DuskLegion.LOGGER.info("Dusk Legion: {} survives the penalty zone", sp.getName().getString());
                continue;
            }
            long left = run.until - now;
            int level = com.dusklegion.data.DuskData.profile(server, sp.getUUID()).level;
            // waves of the sand-dead over the walls, more as the time runs down
            if (left % 200L == 0L) {
                int n = 3 + level / 15 + (int) ((SECONDS * 20L - left) / 600L);
                for (int i = 0; i < n; i++) {
                    spawnDead(dun, run, sp, now);
                }
            }
            // burrowers: the sand marks itself, then bursts
            if (left % 70L == 35L) {
                List<Vec3> at = new ArrayList<>();
                at.add(sp.position());
                for (int i = 0; i < 2; i++) {
                    double ang = dun.random.nextDouble() * Math.PI * 2.0D, d = dun.random.nextDouble() * (RADIUS - 3);
                    at.add(new Vec3(CENTRE.getX() + 0.5D + Math.cos(ang) * d, CENTRE.getY(), CENTRE.getZ() + 0.5D + Math.sin(ang) * d));
                }
                for (Vec3 p : at) {
                    Telegraph.circle(dun, new Vec3(p.x, CENTRE.getY(), p.z), 2.0F, 24, 0xE8B04A);
                    run.burrows.add(new long[]{Double.doubleToLongBits(p.x), Double.doubleToLongBits(p.z), now + 24L});
                }
            }
            for (Iterator<long[]> bi = run.burrows.iterator(); bi.hasNext(); ) {
                long[] b = bi.next();
                if (now < b[2]) {
                    continue;
                }
                bi.remove();
                double x = Double.longBitsToDouble(b[0]), z = Double.longBitsToDouble(b[1]);
                for (LivingEntity e : dun.getEntitiesOfClass(LivingEntity.class, new AABB(x - 2.0D, CENTRE.getY() - 1, z - 2.0D, x + 2.0D, CENTRE.getY() + 3, z + 2.0D))) {
                    if (!e.getPersistentData().contains(MOB) && e.distanceToSqr(x, e.getY(), z) <= 4.0D) {
                        e.hurt(dun.damageSources().magic(), 4.0F);
                        e.setDeltaMovement(e.getDeltaMovement().add(0.0D, 0.6D, 0.0D));
                        e.hurtMarked = true;
                    }
                }
                dun.sendParticles(new net.minecraft.core.particles.BlockParticleOption(net.minecraft.core.particles.ParticleTypes.BLOCK,
                        Blocks.SAND.defaultBlockState()), x, CENTRE.getY() + 0.3D, z, 40, 0.8D, 0.5D, 0.8D, 0.1D);
                dun.playSound(null, BlockPos.containing(x, CENTRE.getY(), z), SoundEvents.SAND_BREAK, SoundSource.HOSTILE, 1.4F, 0.5F);
                Mob burrower = EntityType.SILVERFISH.create(dun);
                if (burrower != null) {
                    burrower.moveTo(x, CENTRE.getY(), z, 0.0F, 0.0F);
                    tag(dun, run, burrower, sp);
                }
            }
        }
    }

    private static void spawnDead(ServerLevel dun, Run run, ServerPlayer sp, long now) {
        Mob m = (dun.random.nextInt(4) == 0 ? EntityType.STRAY : EntityType.HUSK).create(dun);
        if (m == null) {
            return;
        }
        double ang = dun.random.nextDouble() * Math.PI * 2.0D, d = RADIUS - 1.5D;
        m.moveTo(CENTRE.getX() + 0.5D + Math.cos(ang) * d, CENTRE.getY(), CENTRE.getZ() + 0.5D + Math.sin(ang) * d, 0.0F, 0.0F);
        m.finalizeSpawn(dun, dun.getCurrentDifficultyAt(m.blockPosition()), MobSpawnType.MOB_SUMMONED, null, null);
        if (dun.random.nextInt(3) == 0) {
            m.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_SHOVEL));
        }
        tag(dun, run, m, sp);
    }

    private static void tag(ServerLevel dun, Run run, Mob m, ServerPlayer sp) {
        m.getPersistentData().putBoolean(MOB, true);
        m.setPersistenceRequired();
        m.setTarget(sp);
        for (EquipmentSlot s : EquipmentSlot.values()) {
            m.setDropChance(s, 0.0F);
        }
        dun.addFreshEntity(m);
        run.mobs.add(m.getUUID());
    }

    private static void clear(MinecraftServer server, Run run) {
        ServerLevel dun = Gates.dungeonLevel(server);
        if (dun != null) {
            for (UUID u : run.mobs) {
                Entity e = dun.getEntity(u);
                if (e != null) {
                    e.discard();
                }
            }
        }
        run.mobs.clear();
        run.bar.removeAllPlayers();
    }

    /** Back where they were taken from (or to their bed, or spawn). */
    private static void home(ServerPlayer sp) {
        CompoundTag back = sp.getPersistentData().getCompound(RETURN);
        sp.getPersistentData().remove(RETURN);
        ServerLevel to = back.contains("Dim") ? sp.server.getLevel(ResourceKey.create(Registries.DIMENSION, new ResourceLocation(back.getString("Dim")))) : null;
        if (to == null || Gates.isDungeon(to)) {
            to = sp.server.overworld();
            BlockPos s = to.getSharedSpawnPos();
            sp.teleportTo(to, s.getX() + 0.5D, s.getY(), s.getZ() + 0.5D, sp.getYRot(), 0.0F);
        } else {
            sp.teleportTo(to, back.getDouble("X"), back.getDouble("Y"), back.getDouble("Z"), back.getFloat("Yaw"), 0.0F);
        }
        sp.fallDistance = 0.0F;
    }

    /** Dying in the sand ends the penalty: the usual respawn. Their sand-dead go back under. */
    @SubscribeEvent
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && RUNS.containsKey(sp.getUUID())) {
            clear(sp.server, RUNS.remove(sp.getUUID()));
            sp.getPersistentData().remove(RETURN);
            DuskLegion.LOGGER.info("Dusk Legion: {} falls in the penalty zone", sp.getName().getString());
        }
    }

    /** Back in the game after leaving it mid-penalty: set back down where they were taken from. */
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp && sp.getPersistentData().contains(RETURN) && !RUNS.containsKey(sp.getUUID())) {
            home(sp);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Run run = RUNS.remove(event.getEntity().getUUID());
        if (run != null && event.getEntity() instanceof ServerPlayer sp) {
            clear(sp.server, run);
        }
    }

    /** Players respawning keep no return note (a death in there already cleared it). */
    @SubscribeEvent
    public static void onClone(PlayerEvent.Clone event) {
        event.getEntity().getPersistentData().remove(RETURN);
    }
}
