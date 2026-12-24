package com.dusklegion.gate;

import com.dusklegion.DuskLegion;
import net.minecraft.core.BlockPos;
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
        onBreak0(event);
    }

    /** A crystal blade bites harder into what comes out of the gates. */
    @SubscribeEvent
    public static void onManaBlade(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (!(event.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity a) || event.getSource().getDirectEntity() != a
                || event.getEntity().level().isClientSide) {
            return;
        }
        if (!(a.getMainHandItem().getItem() instanceof com.dusklegion.item.ManaBladeItem blade)) {
            return;
        }
        net.minecraft.world.entity.LivingEntity t = event.getEntity();
        if (t.getPersistentData().contains(DungeonRun.TAG) || t instanceof com.dusklegion.beast.GateBeast || t instanceof com.dusklegion.boss.GateBoss) {
            event.setAmount(event.getAmount() + blade.gateBonus);
            if (t.level() instanceof net.minecraft.server.level.ServerLevel sl) {
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.END_ROD, t.getX(), t.getY() + t.getBbHeight() * 0.6D, t.getZ(), 6,
                        0.2D, 0.3D, 0.2D, 0.08D);
            }
        }
    }

    /** A Shieldbearer's shield: blows from in front of it mostly glance off. */
    @SubscribeEvent
    public static void onShieldbearer(net.minecraftforge.event.entity.living.LivingHurtEvent event) {
        if (!event.getEntity().level().isClientSide && event.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity a
                && event.getEntity().getPersistentData().contains(GateRoles.KEY)) {
            event.setAmount(GateRoles.shielded(event.getEntity(), a, event.getAmount()));
        }
    }

    private static void onBreak0(BlockEvent.BreakEvent event) {
        // the crystals that grow in a gate are the one thing in it a pickaxe can take
        if (event.getState().is(com.dusklegion.registry.DLBlocks.GATE_MINABLE)) {
            return;
        }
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

    private static final String[] BLESSINGS = {"might", "warding", "swiftness", "mending", "umbra"};

    /** Kneeling at a shrine: each player once, a blessing of its choosing. */
    @SubscribeEvent
    public static void onShrine(net.minecraftforge.event.entity.player.PlayerInteractEvent.RightClickBlock event) {
        if (!(event.getEntity() instanceof ServerPlayer sp) || !Gates.isDungeon(sp.level())) {
            return;
        }
        Dungeon d = Gates.dungeonAt(sp);
        if (d == null) {
            return;
        }
        for (Dungeon.Room room : d.rooms) {
            if (room.kind != Dungeon.Room.SHRINE || room.altar == null
                    || !(event.getPos().equals(room.altar) || event.getPos().equals(room.altar.above()))) {
                continue;
            }
            event.setCanceled(true);
            event.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
            if (event.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) {
                return;
            }
            kneel(sp, d, room, true);
            return;
        }
    }

    /** A player kneels at a shrine (uses its altar, or crouches beside it): a blessing, once each. */
    static void kneel(ServerPlayer sp, Dungeon d, Dungeon.Room room, boolean tellIfSpent) {
        if (room.blessed.contains(sp.getUUID())) {
            if (tellIfSpent) {
                sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dusklegion.shrine_spent"), true);
            }
            return;
        }
        room.blessed.add(sp.getUUID());
        DungeonData.get(sp.server).setDirty();
        String b = BLESSINGS[sp.getRandom().nextInt(BLESSINGS.length)];
        bless(sp, b);
        ServerLevel level = sp.serverLevel();
        BlockPos a = room.altar;
        level.sendParticles(net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME, a.getX() + 0.5D, a.getY() + 1.2D, a.getZ() + 0.5D, 30,
                0.6D, 0.6D, 0.6D, 0.04D);
        level.playSound(null, a, net.minecraft.sounds.SoundEvents.BEACON_POWER_SELECT, net.minecraft.sounds.SoundSource.BLOCKS, 0.9F, 0.8F);
        sp.displayClientMessage(net.minecraft.network.chat.Component.translatable("message.dusklegion.shrine",
                net.minecraft.network.chat.Component.translatable("blessing.dusklegion." + b)
                        .withStyle(net.minecraft.ChatFormatting.AQUA)), true);
        DuskLegion.LOGGER.info("Dusk Legion: {} kneels at a shrine in gate #{} ({})", sp.getName().getString(), d.id, b);
    }

    private static void bless(ServerPlayer sp, String b) {
        int four = 4 * 60 * 20;
        switch (b) {
            case "might" -> {
                effect(sp, net.minecraft.world.effect.MobEffects.DAMAGE_BOOST, four, 0);
                effect(sp, net.minecraft.world.effect.MobEffects.DIG_SPEED, four, 0);
            }
            case "warding" -> {
                effect(sp, net.minecraft.world.effect.MobEffects.DAMAGE_RESISTANCE, four, 0);
                effect(sp, net.minecraft.world.effect.MobEffects.ABSORPTION, four / 2, 1);
            }
            case "swiftness" -> {
                effect(sp, net.minecraft.world.effect.MobEffects.MOVEMENT_SPEED, four, 1);
                effect(sp, net.minecraft.world.effect.MobEffects.JUMP, four, 0);
            }
            case "mending" -> {
                sp.setHealth(sp.getMaxHealth());
                effect(sp, net.minecraft.world.effect.MobEffects.REGENERATION, 600, 1);
                effect(sp, net.minecraft.world.effect.MobEffects.SATURATION, 40, 0);
            }
            default -> {
                com.dusklegion.data.Profile p = com.dusklegion.data.DuskData.profile(sp.server, sp.getUUID());
                p.umbra = p.maxUmbra();
                com.dusklegion.progress.Ascension.sync(sp);
            }
        }
    }

    private static void effect(ServerPlayer sp, net.minecraft.world.effect.MobEffect e, int ticks, int amp) {
        sp.addEffect(new net.minecraft.world.effect.MobEffectInstance(e, ticks, amp, false, false, true));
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
