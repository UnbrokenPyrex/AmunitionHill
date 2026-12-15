package com.tacztycoon.nightops;

import com.tacztycoon.TaczTycoon;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.registry.ModBlocks;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/** Moves each switched-on flashlight's light: a glow block where the beam lands, and one near the holder. */
@Mod.EventBusSubscriber(modid = TaczTycoon.MODID)
public final class Flashlights {
    private static final double RANGE = 32.0D;
    /** Send the change to clients but wake no neighbours: a light moving through the air must not make sand fall. */
    static final int QUIET = net.minecraft.world.level.block.Block.UPDATE_CLIENTS | net.minecraft.world.level.block.Block.UPDATE_KNOWN_SHAPE;
    /** Light block -> game time it was last lit, per dimension. */
    private static final Map<ResourceKey<Level>, Map<BlockPos, Long>> LIT = new HashMap<>();
    /** The glow blocks each player's light holds now. */
    private static final Map<UUID, List<BlockPos>> HELD = new HashMap<>();
    private static int logged;

    private Flashlights() {
    }

    static boolean isLit(ServerLevel level, BlockPos pos) {
        Long t = LIT.getOrDefault(level.dimension(), Map.of()).get(pos);
        return t != null && level.getGameTime() - t <= 12L;
    }

    private static boolean holding(Player p) {
        return FlashlightItem.isOn(p.getMainHandItem()) || FlashlightItem.isOn(p.getOffhandItem());
    }

    static void clear(Player player) {
        List<BlockPos> held = HELD.remove(player.getUUID());
        if (held == null || !(player.level() instanceof ServerLevel level)) {
            return;
        }
        Map<BlockPos, Long> lit = LIT.getOrDefault(level.dimension(), Map.of());
        for (BlockPos p : held) {
            lit.remove(p);
            if (level.getBlockState(p).is(ModBlocks.FLASHLIGHT_GLOW.get())) {
                level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), QUIET);
            }
        }
    }

    private static boolean free(ServerLevel level, BlockPos p) {
        BlockState s = level.getBlockState(p);
        return (s.isAir() || s.is(ModBlocks.FLASHLIGHT_GLOW.get())) && s.getFluidState().isEmpty();
    }

    @SubscribeEvent
    public static void onPlayerTick(TickEvent.PlayerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || !(event.player instanceof ServerPlayer player) || player.tickCount % 2 != 0) {
            return;
        }
        if (!TycoonConfig.COMMON.flashlightLights.get() || !holding(player) || player.isSpectator()) {
            if (HELD.containsKey(player.getUUID())) {
                clear(player);
            }
            return;
        }
        ServerLevel level = player.serverLevel();
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        BlockHitResult hit = level.clip(new ClipContext(eye, eye.add(look.scale(RANGE)), ClipContext.Block.COLLIDER,
                ClipContext.Fluid.ANY, player));
        List<BlockPos> want = new ArrayList<>(2);
        double dist = RANGE;
        if (hit.getType() != HitResult.Type.MISS) {
            dist = hit.getLocation().distanceTo(eye);
            BlockPos spot = BlockPos.containing(hit.getLocation().subtract(look.scale(0.6D)));
            if (!free(level, spot)) {
                spot = hit.getBlockPos().relative(hit.getDirection());
            }
            if (free(level, spot)) {
                want.add(spot);
            }
        }
        if (dist > 7.0D) {
            BlockPos near = BlockPos.containing(eye.add(look.scale(3.0D)));
            if (free(level, near) && !want.contains(near)) {
                want.add(near);
            }
        }
        Map<BlockPos, Long> lit = LIT.computeIfAbsent(level.dimension(), k -> new HashMap<>());
        long now = level.getGameTime();
        List<BlockPos> old = HELD.getOrDefault(player.getUUID(), List.of());
        for (BlockPos p : old) {
            if (!want.contains(p)) {
                lit.remove(p);
                if (level.getBlockState(p).is(ModBlocks.FLASHLIGHT_GLOW.get()) && !litByOther(player, p)) {
                    level.setBlock(p, net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), QUIET);
                }
            }
        }
        for (BlockPos p : want) {
            lit.put(p, now);
            if (!level.getBlockState(p).is(ModBlocks.FLASHLIGHT_GLOW.get())) {
                level.setBlock(p, ModBlocks.FLASHLIGHT_GLOW.get().defaultBlockState(), QUIET);
            }
        }
        HELD.put(player.getUUID(), want);
        if (logged == 0) {
            logged = 1;
            TaczTycoon.LOGGER.info("TaCZ Tycoon: {}'s flashlight lights {}", player.getName().getString(), want);
        }
    }

    private static boolean litByOther(Player player, BlockPos p) {
        for (Map.Entry<UUID, List<BlockPos>> e : HELD.entrySet()) {
            if (!e.getKey().equals(player.getUUID()) && e.getValue().contains(p)) {
                return true;
            }
        }
        return false;
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        clear(event.getEntity());
    }

    @SubscribeEvent
    public static void onChangeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        HELD.remove(event.getEntity().getUUID());
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        LIT.clear();
        HELD.clear();
    }
}
