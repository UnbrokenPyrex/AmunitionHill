package com.dusklegion.command;

import com.dusklegion.DuskLegion;
import com.dusklegion.data.DuskData;
import com.dusklegion.data.LegionRecord;
import com.dusklegion.data.Profile;
import com.dusklegion.data.Progression;
import com.dusklegion.echo.EchoEntity;
import com.dusklegion.echo.Echoes;
import com.dusklegion.progress.Ascension;
import com.dusklegion.shadow.Legion;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.UuidArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.UUID;

/**
 * /dusk: everyone's own stats; admins can set levels, give experience, leave an echo of a living mob, or make a mob a
 * shadow of any (even offline) caller outright.
 */
@Mod.EventBusSubscriber(modid = DuskLegion.MODID)
public final class DuskCommand {
    private DuskCommand() {
    }

    @SubscribeEvent
    public static void register(RegisterCommandsEvent event) {
        CommandDispatcher<CommandSourceStack> d = event.getDispatcher();
        d.register(Commands.literal("dusk")
                .then(Commands.literal("stats").executes(ctx -> stats(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                .then(stanceTree(Commands.literal("stance"), false))
                .then(Commands.literal("gates").executes(ctx -> gates(ctx.getSource(), ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("admin").requires(s -> s.hasPermission(2))
                        .then(Commands.literal("level").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("level", IntegerArgumentType.integer(1, 1000)).executes(ctx -> setLevel(ctx.getSource(),
                                        EntityArgument.getPlayer(ctx, "player"), IntegerArgumentType.getInteger(ctx, "level"))))))
                        .then(Commands.literal("xp").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", LongArgumentType.longArg(1)).executes(ctx -> {
                                    Ascension.giveXp(EntityArgument.getPlayer(ctx, "player"), LongArgumentType.getLong(ctx, "amount"));
                                    return 1;
                                }))))
                        .then(Commands.literal("echo").then(Commands.argument("target", EntityArgument.entity())
                                .then(Commands.argument("player", EntityArgument.player()).executes(ctx -> echo(ctx.getSource(),
                                        EntityArgument.getEntity(ctx, "target"), EntityArgument.getPlayer(ctx, "player"))))))
                        .then(Commands.literal("raise").then(Commands.argument("target", EntityArgument.entity())
                                .then(Commands.argument("owner", UuidArgument.uuid()).executes(ctx -> raise(ctx.getSource(),
                                        EntityArgument.getEntity(ctx, "target"), UuidArgument.getUuid(ctx, "owner"))))))
                        .then(Commands.literal("stance").then(stanceTree(Commands.argument("player", EntityArgument.player()), true)))
                        .then(Commands.literal("arise").then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                            int n = com.dusklegion.shadow.Legion.arise(EntityArgument.getPlayer(ctx, "player"));
                            ctx.getSource().sendSuccess(() -> Component.literal(n + " shadows arise"), true);
                            return n;
                        })))
                        .then(gateTree())
                        .then(Commands.literal("boss").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.literal("pale_knight").executes(ctx -> boss(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), "pale_knight")))
                                .then(Commands.literal("sunscarred").executes(ctx -> boss(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), "sunscarred")))
                                .then(Commands.literal("hollow_choir").executes(ctx -> boss(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), "hollow_choir")))
                                .then(Commands.literal("red_maw").executes(ctx -> boss(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), "red_maw")))
                                .then(Commands.literal("nhaal").executes(ctx -> boss(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), "nhaal")))))
                        .then(Commands.literal("bossmove").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("move", IntegerArgumentType.integer(1, 60)).executes(ctx -> bossMove(ctx.getSource(),
                                        EntityArgument.getPlayer(ctx, "player"), IntegerArgumentType.getInteger(ctx, "move"))))))
                        .then(Commands.literal("legion").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.literal("summon").executes(ctx -> {
                                    com.dusklegion.shadow.Legion.summonAll(EntityArgument.getPlayer(ctx, "player"));
                                    return 1;
                                }))
                                .then(Commands.literal("dismiss").executes(ctx -> {
                                    com.dusklegion.shadow.Legion.dismissAll(EntityArgument.getPlayer(ctx, "player"), false);
                                    return 1;
                                }))))
                        .then(Commands.literal("calling").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("calling", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .suggests((c, sb) -> net.minecraft.commands.SharedSuggestionProvider.suggest(callingWords(), sb))
                                        .executes(ctx -> calling(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "calling"))))))
                        .then(Commands.literal("arm").then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                            // the nearest of the player's shadows with hands takes the gun in their hand
                            ServerPlayer sp = EntityArgument.getPlayer(ctx, "player");
                            for (Mob m : sp.serverLevel().getEntitiesOfClass(Mob.class, sp.getBoundingBox().inflate(16.0D),
                                    e -> com.dusklegion.shadow.Shadows.isShadow(e) && sp.getUUID().equals(com.dusklegion.shadow.Shadows.owner(e))
                                            && !com.dusklegion.shadow.Shadows.isTransient(e))) {
                                if (m instanceof net.minecraft.world.entity.monster.Zombie || m instanceof net.minecraft.world.entity.monster.AbstractSkeleton) {
                                    com.dusklegion.shadow.ShadowEvents.arm(sp, m, sp.getMainHandItem());
                                    return 1;
                                }
                            }
                            ctx.getSource().sendFailure(Component.literal("No shadow with hands near"));
                            return 0;
                        })))
                        .then(Commands.literal("bond").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("bond", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .suggests((c, sb) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                java.util.Arrays.stream(com.dusklegion.shadow.Bonds.Bond.values()).map(x -> x.id), sb))
                                        .executes(ctx -> {
                                            com.dusklegion.shadow.Bonds.Bond b = com.dusklegion.shadow.Bonds.Bond.byId(
                                                    com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "bond"));
                                            boolean ok = b != null && com.dusklegion.shadow.Bonds.force(EntityArgument.getPlayer(ctx, "player"), b);
                                            if (ok) {
                                                ctx.getSource().sendSuccess(() -> Component.literal("Bond art " + b.id), true);
                                            } else {
                                                ctx.getSource().sendFailure(Component.literal("No pair (or no foe) for that bond art"));
                                            }
                                            return ok ? 1 : 0;
                                        }))))
                        .then(Commands.literal("quest").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.literal("finish").executes(ctx -> {
                                    com.dusklegion.progress.DailyQuest.finishNow(EntityArgument.getPlayer(ctx, "player"));
                                    return 1;
                                }))
                                .then(Commands.literal("expire").executes(ctx -> {
                                    com.dusklegion.progress.DailyQuest.expireNow(EntityArgument.getPlayer(ctx, "player"));
                                    return 1;
                                }))
                                .then(Commands.literal("give").then(Commands.argument("quest", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                com.dusklegion.progress.QuestBook.ALL.stream().map(com.dusklegion.progress.QuestDef::id), b))
                                        .executes(ctx -> {
                                            String id = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "quest");
                                            boolean ok = com.dusklegion.progress.DailyQuest.give(EntityArgument.getPlayer(ctx, "player"), id);
                                            if (!ok) {
                                                ctx.getSource().sendFailure(Component.literal("No daily quest " + id));
                                            }
                                            return ok ? 1 : 0;
                                        })))))
                        .then(Commands.literal("questcheck").executes(ctx -> {
                            int bad = com.dusklegion.progress.DailyQuest.validate(ctx.getSource().getServer());
                            int all = com.dusklegion.progress.QuestBook.ALL.size();
                            if (bad == 0) {
                                com.dusklegion.DuskLegion.LOGGER.info("Dusk test: {} daily quests, all valid", all);
                            } else {
                                com.dusklegion.DuskLegion.LOGGER.warn("Dusk test: {} of {} daily quests have problems", bad, all);
                            }
                            ctx.getSource().sendSuccess(() -> Component.literal(all + " daily quests, " + bad + " with problems"), true);
                            return bad == 0 ? 1 : 0;
                        }))
                        .then(Commands.literal("hall").then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.literal("master").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"), -1)))
                                .then(Commands.literal("lieutenant").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.LIEUTENANT)))
                                .then(Commands.literal("shrine").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.SHRINE)))
                                .then(Commands.literal("vault").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.VAULT)))
                                .then(Commands.literal("watchers").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.WATCHERS)))
                                .then(Commands.literal("runes").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.RUNES)))
                                .then(Commands.literal("sanctuary").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.SANCTUARY)))
                                .then(Commands.literal("treasure").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.TREASURE)))
                                .then(Commands.literal("gauntlet").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.GAUNTLET)))
                                .then(Commands.literal("hold").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.HOLD)))
                                .then(Commands.literal("balcony").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.BALCONY)))
                                .then(Commands.literal("seals").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.SEALS)))
                                .then(Commands.literal("pyre").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.PYRE)))
                                .then(Commands.literal("mirror").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.MIRROR)))
                                .then(Commands.literal("lightless").executes(ctx -> hall(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                        -100 - com.dusklegion.gate.Dungeon.Room.LIGHTLESS)))
                                .then(Commands.argument("n", IntegerArgumentType.integer(0, 64)).executes(ctx -> hall(ctx.getSource(),
                                        EntityArgument.getPlayer(ctx, "player"), IntegerArgumentType.getInteger(ctx, "n"))))))
                        .then(Commands.literal("buildgates").executes(ctx -> buildGates(ctx.getSource())))
                        .then(Commands.literal("hordetest").executes(ctx -> hordeTest(ctx.getSource())))
                        .then(Commands.literal("closegate").then(Commands.argument("id", IntegerArgumentType.integer(1)).executes(ctx -> {
                            com.dusklegion.gate.Dungeon dg = com.dusklegion.gate.DungeonData.get(ctx.getSource().getServer())
                                    .byId(IntegerArgumentType.getInteger(ctx, "id"));
                            if (dg == null || dg.closed) {
                                ctx.getSource().sendFailure(Component.literal("No such open gate"));
                                return 0;
                            }
                            com.dusklegion.gate.Gates.close(ctx.getSource().getServer(), dg, "command");
                            ctx.getSource().sendSuccess(() -> Component.literal("Gate #" + dg.id + " closes"), true);
                            return 1;
                        })))
                        .then(Commands.literal("umbra").then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                            ServerPlayer sp = EntityArgument.getPlayer(ctx, "player");
                            Profile p = DuskData.profile(sp.server, sp.getUUID());
                            p.umbra = p.maxUmbra();
                            Ascension.sync(sp);
                            return 1;
                        })))));
    }

    /** /dusk admin gate <player> <pale|amber|crimson|violet|black>: a gate opens a few blocks in front of them. */
    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack> gateTree() {
        var who = Commands.argument("player", EntityArgument.player());
        for (com.dusklegion.gate.GateTier t : com.dusklegion.gate.GateTier.values()) {
            who.then(Commands.literal(t.id).executes(ctx -> openGate(ctx, t, null, -1))
                    .then(Commands.argument("omens", IntegerArgumentType.integer(0, 31))
                            .executes(ctx -> openGate(ctx, t, null, IntegerArgumentType.getInteger(ctx, "omens")))));
        }
        // or a kind of gate by name (its rank goes with it)
        for (com.dusklegion.gate.GateType k : com.dusklegion.gate.GateType.values()) {
            who.then(Commands.literal(k.id).executes(ctx -> openGate(ctx, k.tier, k, -1))
                    .then(Commands.argument("omens", IntegerArgumentType.integer(0, 31))
                            .executes(ctx -> openGate(ctx, k.tier, k, IntegerArgumentType.getInteger(ctx, "omens")))));
        }
        return Commands.literal("gate").then(who);
    }

    private static int openGate(com.mojang.brigadier.context.CommandContext<CommandSourceStack> ctx, com.dusklegion.gate.GateTier t,
                                @javax.annotation.Nullable com.dusklegion.gate.GateType kind, int omens)
            throws com.mojang.brigadier.exceptions.CommandSyntaxException {
        ServerPlayer sp = EntityArgument.getPlayer(ctx, "player");
        ServerLevel level = sp.serverLevel();
        if (com.dusklegion.gate.Gates.isDungeon(level)) {
            ctx.getSource().sendFailure(Component.literal("Not inside a gate"));
            return 0;
        }
        net.minecraft.world.phys.Vec3 look = sp.getLookAngle().multiply(1.0D, 0.0D, 1.0D).normalize();
        net.minecraft.core.BlockPos at = net.minecraft.core.BlockPos.containing(sp.getX() + look.x * 6.0D, sp.getY(), sp.getZ() + look.z * 6.0D);
        // face the gate back at the player
        float yaw = (float) Math.toDegrees(Math.atan2(look.x, -look.z));
        com.dusklegion.gate.Dungeon d = com.dusklegion.gate.Gates.open(level, at, t, kind, yaw, omens);
        if (d == null) {
            ctx.getSource().sendFailure(Component.literal("The gate would not open"));
            return 0;
        }
        ctx.getSource().sendSuccess(() -> Component.literal("A " + t.id + " gate (" + d.type.id + ", #" + d.id + ") opens"), true);
        return d.id;
    }

    /**
     * /dusk admin buildgates: opens a gate of every kind by the world spawn, builds its dungeon at once and closes it again
     * (a test that every kind of gate builds).
     */
    private static int buildGates(CommandSourceStack src) {
        ServerLevel level = src.getServer().overworld();
        ServerLevel dun = com.dusklegion.gate.Gates.dungeonLevel(src.getServer());
        if (dun == null) {
            src.sendFailure(Component.literal("No dungeon dimension"));
            return 0;
        }
        net.minecraft.core.BlockPos at = level.getSharedSpawnPos();
        int ok = 0;
        for (com.dusklegion.gate.GateType k : com.dusklegion.gate.GateType.values()) {
            com.dusklegion.gate.Dungeon d = com.dusklegion.gate.Gates.open(level, at, k.tier, k, 0.0F, 0);
            if (d == null) {
                continue;
            }
            try {
                long t0 = System.nanoTime();
                com.dusklegion.gate.DungeonBuilder.build(dun, d);
                int halls = d.rooms.size();
                com.dusklegion.DuskLegion.LOGGER.info("Dusk test: built the {} gate ({} rooms, {} mana crystal clusters, {} ms)", k.id, halls,
                        com.dusklegion.gate.DungeonBuilder.lastCrystals, (System.nanoTime() - t0) / 1000000L);
                ok++;
            } catch (RuntimeException e) {
                com.dusklegion.DuskLegion.LOGGER.error("Dusk test: the {} gate failed to build", k.id, e);
            }
            com.dusklegion.gate.Gates.close(src.getServer(), d, "test");
        }
        final int built = ok;
        src.sendSuccess(() -> Component.literal("Built " + built + " of " + com.dusklegion.gate.GateType.values().length + " kinds of gate"), true);
        return built;
    }

    /**
     * /dusk admin hordetest: what TaCZ Tycoon says of its war (stormy, ticks to tonight's horde), and a gate opened by the
     * world spawn for the horde to seal (a test that gates keep to Tycoon's hordes).
     */
    private static int hordeTest(CommandSourceStack src) {
        ServerLevel level = src.getServer().overworld();
        boolean stormy = com.dusklegion.compat.TycoonBridge.stormy(src.getServer());
        long in = com.dusklegion.compat.TycoonBridge.hordeIn(src.getServer());
        com.dusklegion.gate.Dungeon d = com.dusklegion.gate.Gates.open(level, level.getSharedSpawnPos(), com.dusklegion.gate.GateTier.PALE, 0.0F);
        com.dusklegion.DuskLegion.LOGGER.info("Dusk test: horde state: stormy {}, horde in {} ticks; a test gate #{} opens", stormy, in,
                d == null ? -1 : d.id);
        src.sendSuccess(() -> Component.literal("stormy " + stormy + ", horde in " + in + " ticks"), true);
        return d == null ? 0 : 1;
    }

    /** /dusk admin hall <player> <n|master>: to a hall of the dungeon they are in (0 is the first, where the way out is). */
    private static java.util.List<String> callingWords() {
        java.util.List<String> out = new java.util.ArrayList<>(java.util.List.of("mix", "natural"));
        for (com.dusklegion.shadow.Calling c : com.dusklegion.shadow.Calling.values()) {
            out.add(c.id);
        }
        return out;
    }

    /**
     * /dusk admin calling <player> <calling|natural|mix>: every shadow in the field takes it ("mix": one of each calling in
     * turn; the first is raised to Wraith so it can be the Herald).
     */
    private static int calling(CommandSourceStack src, ServerPlayer sp, String what) {
        com.dusklegion.data.Profile p = com.dusklegion.data.DuskData.profile(sp.server, sp.getUUID());
        int i = 0;
        com.dusklegion.shadow.Calling[] all = com.dusklegion.shadow.Calling.values();
        for (com.dusklegion.data.LegionRecord r : p.legion) {
            if (!r.deployed) {
                continue;
            }
            int idx;
            if ("mix".equals(what)) {
                com.dusklegion.shadow.Calling c = all[(all.length - 1 + i) % all.length];
                if (c == com.dusklegion.shadow.Calling.HERALD && r.rank < c.minRank) {
                    r.kills = Math.max(r.kills, com.dusklegion.data.Progression.RANK_KILLS[c.minRank]);
                    r.rank = c.minRank;
                    if (r.entity != null && com.dusklegion.shadow.Shadows.find(sp.server, r.entity) instanceof net.minecraft.world.entity.Mob m) {
                        com.dusklegion.shadow.Shadows.setRank(m, r.rank);
                        com.dusklegion.shadow.Shadows.applyModifiers(m);
                    }
                }
                idx = c.ordinal();
            } else if ("natural".equals(what)) {
                idx = -1;
            } else {
                idx = -2;
                for (com.dusklegion.shadow.Calling c : all) {
                    if (c.id.equals(what)) {
                        idx = c.ordinal();
                    }
                }
                if (idx == -2) {
                    src.sendFailure(Component.literal("No such calling: " + what));
                    return 0;
                }
            }
            com.dusklegion.shadow.Legion.setCalling(sp, r, idx, true);
            DuskLegion.LOGGER.info("Dusk Legion: (admin) {}'s shadow {} takes the {} calling", sp.getScoreboardName(), r.type,
                    idx < 0 ? "natural" : all[idx].id);
            i++;
        }
        com.dusklegion.data.DuskData.dirty(sp.server);
        Ascension.syncLegion(sp);
        final int n = i;
        src.sendSuccess(() -> Component.literal(n + " shadows take the calling " + what), true);
        return n;
    }

    private static int hall(CommandSourceStack src, ServerPlayer sp, int n) {
        com.dusklegion.gate.Dungeon d = com.dusklegion.gate.Gates.dungeonAt(sp);
        if (d == null) {
            src.sendFailure(Component.literal(sp.getScoreboardName() + " is not inside a gate"));
            return 0;
        }
        int i = n == -1 ? d.masterIndex() : Math.min(Math.max(0, n), d.rooms.size() - 1);
        if (n <= -100) {
            int kind = -100 - n;
            i = -1;
            for (int k = 0; k < d.rooms.size(); k++) {
                if (d.rooms.get(k).kind == kind && !d.rooms.get(k).master) {
                    i = k;
                    break;
                }
            }
            if (i < 0 && com.dusklegion.gate.DungeonBuilder.convertible(kind)) {
                // none of that kind in this gate: the next untouched plain hall on the way becomes one
                for (int k = 1; k < d.rooms.size(); k++) {
                    com.dusklegion.gate.Dungeon.Room rm = d.rooms.get(k);
                    if (rm.kind == com.dusklegion.gate.Dungeon.Room.NORMAL && rm.state == 0 && !rm.master && !rm.side && !rm.start) {
                        com.dusklegion.gate.DungeonBuilder.convert(sp.serverLevel(), d, rm, kind);
                        i = k;
                        break;
                    }
                }
            }
            if (i < 0 && com.dusklegion.gate.DungeonBuilder.convertible(kind)) {
                // every plain hall is taken: one of the plainer ones (a fight, a vault, the Watchers, the runes) is put back and remade
                for (int pass = 0; pass < 2 && i < 0; pass++) {
                    for (int k = 1; k < d.masterIndex(); k++) {
                        com.dusklegion.gate.Dungeon.Room rm = d.rooms.get(k);
                        boolean plain = rm.kind == com.dusklegion.gate.Dungeon.Room.NORMAL || rm.kind == com.dusklegion.gate.Dungeon.Room.VAULT
                                || rm.kind == com.dusklegion.gate.Dungeon.Room.WATCHERS || rm.kind == com.dusklegion.gate.Dungeon.Room.RUNES
                                || pass == 1 && com.dusklegion.gate.DungeonBuilder.convertible(rm.kind) && rm.kind != kind;
                        if (plain && !rm.side && !rm.master && !rm.start && (pass == 1 || rm.state == 0)
                                && !rm.inside().contains(sp.position())) {
                            com.dusklegion.gate.DungeonRun.rearm(sp.serverLevel(), d, k);
                            com.dusklegion.gate.DungeonBuilder.convert(sp.serverLevel(), d, rm, kind);
                            i = k;
                            break;
                        }
                    }
                }
            }
            if (i < 0) {
                src.sendFailure(Component.literal("Gate #" + d.id + " has no such hall"));
                return 0;
            }
        }
        net.minecraft.core.BlockPos c = d.rooms.get(i).centre();
        // in front of a shrine's altar, looking at it; elsewhere just off the middle (on its floor, whatever shape the hall has)
        boolean shrine = d.rooms.get(i).kind == com.dusklegion.gate.Dungeon.Room.SHRINE;
        net.minecraft.core.BlockPos at = new net.minecraft.core.BlockPos(c.getX(), d.rooms.get(i).floorY + 1, c.getZ() + 2);
        if (!shrine && !com.dusklegion.gate.GateHazards.standable(sp.serverLevel(), at)) {
            at = com.dusklegion.gate.GateHazards.safe(sp.serverLevel(), d.rooms.get(i), at);
        }
        sp.teleportTo(sp.serverLevel(), at.getX() + 0.5D, at.getY(), at.getZ() + 0.5D, shrine ? 180.0F : sp.getYRot(),
                shrine ? 24.0F : 0.0F);
        final int hall = i;
        src.sendSuccess(() -> Component.literal("To hall " + hall + " of gate #" + d.id), true);
        return hall;
    }

    /** /dusk admin boss <player> <kind>: a gate's master stands up eight blocks in front of them (with its own bar). */
    private static int boss(CommandSourceStack src, ServerPlayer sp, String kind) {
        net.minecraft.world.entity.EntityType<?> type = switch (kind) {
            case "sunscarred" -> com.dusklegion.registry.DLEntities.SUNSCARRED.get();
            case "hollow_choir" -> com.dusklegion.registry.DLEntities.HOLLOW_CHOIR.get();
            case "red_maw" -> com.dusklegion.registry.DLEntities.RED_MAW.get();
            case "nhaal" -> com.dusklegion.registry.DLEntities.NHAAL.get();
            default -> com.dusklegion.registry.DLEntities.PALE_KNIGHT.get();
        };
        net.minecraft.world.entity.Entity e = type.create(sp.serverLevel());
        if (!(e instanceof com.dusklegion.boss.GateBoss b)) {
            return 0;
        }
        net.minecraft.world.phys.Vec3 look = sp.getLookAngle().multiply(1.0D, 0.0D, 1.0D).normalize();
        b.moveTo(sp.getX() + look.x * 8.0D, sp.getY(), sp.getZ() + look.z * 8.0D, sp.getYRot() + 180.0F, 0.0F);
        b.finalizeSpawn(sp.serverLevel(), sp.serverLevel().getCurrentDifficultyAt(b.blockPosition()), net.minecraft.world.entity.MobSpawnType.COMMAND, null, null);
        sp.serverLevel().addFreshEntity(b);
        int tier = switch (kind) {
            case "sunscarred" -> 1;
            case "red_maw" -> 2;
            case "hollow_choir" -> 3;
            case "nhaal" -> 4;
            default -> 0;
        };
        com.dusklegion.network.DLNetwork.sendTo(sp, new com.dusklegion.network.SystemPacket(com.dusklegion.network.SystemPacket.BOSS, b.nameKey(), "", tier));
        src.sendSuccess(() -> Component.literal("A " + kind + " stands up"), true);
        com.dusklegion.DuskLegion.LOGGER.info("Dusk Legion boss: a {} stands up before {}", kind, sp.getName().getString());
        return 1;
    }

    /** /dusk admin bossmove <player> <move>: the nearest boss to them uses that move now. */
    private static int bossMove(CommandSourceStack src, ServerPlayer sp, int move) {
        java.util.List<com.dusklegion.boss.GateBoss> near = sp.serverLevel().getEntitiesOfClass(com.dusklegion.boss.GateBoss.class,
                sp.getBoundingBox().inflate(40.0D), b -> b.isAlive());
        near.sort(java.util.Comparator.comparingDouble(b -> b.distanceToSqr(sp)));
        if (!near.isEmpty() && move == com.dusklegion.boss.GateBoss.STAGGER) {
            near.get(0).stagger();
            com.dusklegion.DuskLegion.LOGGER.info("Dusk Legion boss: {} staggered (by command)", near.get(0).getName().getString());
            return 1;
        }
        if (near.isEmpty() || !near.get(0).force(move)) {
            src.sendFailure(Component.literal("No boss near with that move"));
            return 0;
        }
        com.dusklegion.DuskLegion.LOGGER.info("Dusk Legion boss: {} uses move {} (by command)", near.get(0).getName().getString(), move);
        return 1;
    }

    /** /dusk gates: the open gates near you. */
    private static int gates(CommandSourceStack src, ServerPlayer sp) {
        long now = sp.server.overworld().getGameTime();
        int n = 0;
        for (com.dusklegion.gate.Dungeon d : com.dusklegion.gate.DungeonData.get(sp.server).dungeons.values()) {
            if (d.closed || !d.gateDim.equals(sp.level().dimension().location().toString())) {
                continue;
            }
            int dist = (int) Math.sqrt(d.gatePos.distSqr(sp.blockPosition()));
            long left = Math.max(0L, (d.openUntil - now) / 20L);
            String line = String.format(java.util.Locale.ROOT, "#%d %s gate at %d %d %d (%d blocks) - level %d+, %s, closes in %d:%02d", d.id,
                    d.tier.id, d.gatePos.getX(), d.gatePos.getY(), d.gatePos.getZ(), dist, d.tier.level, d.cleared ? "cleared" : "master waiting",
                    left / 60L, left % 60L);
            net.minecraft.network.chat.MutableComponent msg = Component.literal(line).withStyle(s -> s.withColor(d.tier.color));
            if (d.omens != 0) {
                msg.append(Component.literal(" - ")).append(com.dusklegion.gate.Omen.line(d.omens));
            }
            src.sendSuccess(() -> msg, false);
            n++;
        }
        if (n == 0) {
            src.sendSuccess(() -> Component.literal("No gates are open in this world right now."), false);
        }
        return n;
    }

    /** /dusk stance <lurk|escort|hunt|guard|stand_down> for yourself, or /dusk admin stance <player> <stance>. */
    private static <T extends com.mojang.brigadier.builder.ArgumentBuilder<CommandSourceStack, T>> T stanceTree(T node, boolean forPlayer) {
        for (com.dusklegion.shadow.Stance st : com.dusklegion.shadow.Stance.values()) {
            node.then(Commands.literal(st.id).executes(ctx -> {
                ServerPlayer sp = forPlayer ? EntityArgument.getPlayer(ctx, "player") : ctx.getSource().getPlayerOrException();
                com.dusklegion.shadow.Legion.setStance(sp, st);
                return 1;
            }));
        }
        return node;
    }

    private static int stats(CommandSourceStack src, ServerPlayer sp) {
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        src.sendSuccess(() -> Component.literal(String.format(java.util.Locale.ROOT,
                "Level %d (%d/%d xp), %d points, Umbra %.0f/%.0f, legion %d (%d out of %d), bind power %.0f", p.level, p.xp,
                Progression.xpToNext(p.level), p.points, p.umbra, p.maxUmbra(), p.legion.size(), p.deployedCount(), p.capacity(),
                Progression.bindPower(p))), false);
        return 1;
    }

    private static int setLevel(CommandSourceStack src, ServerPlayer sp, int level) {
        Profile p = DuskData.profile(sp.server, sp.getUUID());
        int old = p.level;
        p.level = level;
        p.xp = 0;
        p.points = Math.max(0, p.points + (level - old) * com.dusklegion.config.DLConfig.COMMON.pointsPerLevel.get());
        if (p.canBind()) {
            p.awakened = true;
        }
        p.umbra = p.maxUmbra();
        Ascension.applyStats(sp, p);
        Ascension.sync(sp);
        src.sendSuccess(() -> Component.literal(sp.getName().getString() + " is now level " + level), true);
        return 1;
    }

    /** Kill a mob as if this player did, leaving an echo they can bind. */
    private static int echo(CommandSourceStack src, Entity target, ServerPlayer sp) {
        if (!(target instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) {
            src.sendFailure(Component.literal("Not a mob"));
            return 0;
        }
        EchoEntity echo = Echoes.spawn(level, mob, sp.getUUID());
        mob.discard();
        src.sendSuccess(() -> Component.literal("An echo lingers (power " + Math.round(echo.power()) + ")"), true);
        return 1;
    }

    /** Make a living mob a shadow of the given caller, at once (no echo, no chance). */
    private static int raise(CommandSourceStack src, Entity target, UUID owner) {
        if (!(target instanceof Mob mob) || !(mob.level() instanceof ServerLevel level)) {
            src.sendFailure(Component.literal("Not a mob"));
            return 0;
        }
        Profile p = DuskData.profile(level.getServer(), owner);
        LegionRecord r = new LegionRecord(String.valueOf(net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getKey(mob.getType())),
                Echoes.snapshot(mob), mob.getName().getString(), mob.getMaxHealth(), Echoes.power(mob));
        p.legion.add(r);
        net.minecraft.world.phys.Vec3 at = mob.position();
        mob.discard();
        Mob shadow = Legion.deploy(level, owner, r, at);
        DuskData.dirty(level.getServer());
        ServerPlayer online = level.getServer().getPlayerList().getPlayer(owner);
        if (online != null) {
            Ascension.sync(online);
            Ascension.syncLegion(online);
        }
        src.sendSuccess(() -> Component.literal(shadow == null ? "Could not raise it" : "A shadow " + r.type + " rises"), true);
        return shadow == null ? 0 : 1;
    }
}
