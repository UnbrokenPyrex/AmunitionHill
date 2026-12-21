package com.dusklegion.gate;

import com.dusklegion.DuskLegion;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.entity.EntityMobGriefingEvent;
import net.minecraftforge.event.entity.EntityTeleportEvent;
import net.minecraftforge.event.entity.EntityTravelToDimensionEvent;
import net.minecraftforge.event.entity.player.FillBucketEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.Event;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/**
 * A dungeon keeps its shape: its walls cannot be broken, built on, flooded or blown open, so its halls are fought as
 * they were made. Its creatures never leave it, by the gate or any other way.
 */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID)
public final class GateEvents {
    private GateEvents() {
    }

    private static boolean shut(Level level, Player p) {
        return Gates.isDungeon(level) && (p == null || !p.isCreative());
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getLevel() instanceof Level l && shut(l, event.getPlayer())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (event.getLevel() instanceof Level l && Gates.isDungeon(l)
                && !(event.getEntity() instanceof Player p && p.isCreative())) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBucket(FillBucketEvent event) {
        if (shut(event.getLevel(), event.getEntity())) {
            event.setResult(Event.Result.DENY);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onGrief(EntityMobGriefingEvent event) {
        Entity e = event.getEntity();
        if (e != null && Gates.isDungeon(e.level())) {
            event.setResult(Event.Result.DENY);
        }
    }

    @SubscribeEvent
    public static void onExplode(ExplosionEvent.Detonate event) {
        if (Gates.isDungeon(event.getLevel())) {
            event.getAffectedBlocks().clear();
        }
    }

    /** Chorus fruit would skip a sealed hall's bars. */
    @SubscribeEvent
    public static void onChorus(EntityTeleportEvent.ChorusFruit event) {
        if (Gates.isDungeon(event.getEntity().level())) {
            event.setCanceled(true);
        }
    }

    /** Nothing that belongs to a gate ever leaves its dungeon, and nothing but players (and their shadows) goes in. */
    @SubscribeEvent
    public static void onTravel(EntityTravelToDimensionEvent event) {
        Entity e = event.getEntity();
        if (e instanceof Player) {
            return;
        }
        if (e.getPersistentData().contains(DungeonRun.TAG) || Gates.isDungeon(e.level()) || event.getDimension().equals(Gates.DUNGEON)) {
            if (!com.dusklegion.shadow.Shadows.isShadow(e)) {
                event.setCanceled(true);
            }
        }
    }

    /** Logging in inside a gate that has since closed: out beside where it stood (or home). */
    @SubscribeEvent
    public static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || !Gates.isDungeon(sp.level())) {
            return;
        }
        Dungeon d = Gates.dungeonAt(sp);
        if (d == null || d.closed) {
            if (d != null) {
                Gates.leave(sp, d);
            } else {
                ServerLevel home = sp.server.getLevel(sp.getRespawnDimension());
                if (home == null || Gates.isDungeon(home)) {
                    home = sp.server.overworld();
                }
                var spawn = home.getSharedSpawnPos();
                sp.teleportTo(home, spawn.getX() + 0.5D, spawn.getY(), spawn.getZ() + 0.5D, sp.getYRot(), 0.0F);
            }
        }
        Gates.sync(sp);
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        Gates.forget(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer sp) {
            Gates.sync(sp);
        }
    }
}
