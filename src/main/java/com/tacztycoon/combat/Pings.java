package com.tacztycoon.combat;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.network.HitDirPacket;
import com.tacztycoon.network.PingShowPacket;
import com.tacztycoon.network.TycoonNetwork;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Co-op pings (a player marks a spot or an enemy for everyone near them) and the direction of each hit a player takes,
 * which the client draws around the crosshair.
 */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class Pings {
    private static final double SEND_RANGE = 512.0D;
    private static final double MAX_REACH = 256.0D;
    private static final Map<UUID, Long> LAST = new HashMap<>();
    private static int logged;

    private Pings() {
    }

    /** A player pinged (x, y, z), or the entity with that id. Everyone in range (teammates only, if the player is in a team) sees it. */
    public static void ping(ServerPlayer player, double x, double y, double z, int entityId) {
        long now = player.serverLevel().getGameTime();
        Long last = LAST.get(player.getUUID());
        if ((last != null && now - last < 10L) || player.isSpectator()) {
            return;
        }
        LAST.put(player.getUUID(), now);
        Vec3 at = new Vec3(x, y, z);
        int kind = 0;
        int id = -1;
        if (entityId >= 0) {
            Entity e = player.serverLevel().getEntity(entityId);
            if (e != null && e != player && e.distanceToSqr(player) <= MAX_REACH * MAX_REACH) {
                id = e.getId();
                at = e.position().add(0.0D, e.getBbHeight(), 0.0D);
                kind = com.tacztycoon.compat.DuskShadows.hostile(e) ? 1 : 2;
            }
        }
        if (at.distanceToSqr(player.position()) > MAX_REACH * MAX_REACH) {
            return;
        }
        PingShowPacket msg = new PingShowPacket(player.getName().getString(), at.x, at.y, at.z, id, kind);
        for (ServerPlayer p : player.serverLevel().players()) {
            if (p.distanceToSqr(at) <= SEND_RANGE * SEND_RANGE && (player.getTeam() == null || p == player || p.isAlliedTo(player))) {
                TycoonNetwork.sendTo(p, msg);
            }
        }
        if (logged++ < 5) {
            TaczTycoon.LOGGER.info("TaCZ Tycoon: {} pinged {} at {}", player.getName().getString(),
                    kind == 1 ? "an enemy" : kind == 2 ? "something" : "a spot",
                    String.format(java.util.Locale.ROOT, "%.0f, %.0f, %.0f", at.x, at.y, at.z));
        }
    }

    /** Every hit a player takes from something with a position (a shooter, a mob, an explosion) is shown on their screen. */
    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || event.getAmount() <= 0.0F) {
            return;
        }
        DamageSource src = event.getSource();
        Entity cause = src.getEntity() != null ? src.getEntity() : src.getDirectEntity();
        Vec3 from = cause != null ? cause.position() : src.getSourcePosition();
        if (from == null || cause == player) {
            return;
        }
        double dx = from.x - player.getX(), dz = from.z - player.getZ();
        if (dx * dx + dz * dz < 0.04D) {
            return; // from straight above or below: no direction to show
        }
        TycoonNetwork.sendTo(player, new HitDirPacket(from.x, from.z));
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        LAST.remove(event.getEntity().getUUID());
    }
}
