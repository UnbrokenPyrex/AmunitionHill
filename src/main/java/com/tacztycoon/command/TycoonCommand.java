package com.tacztycoon.command;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.tacztycoon.economy.Bank;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Money;
import com.tacztycoon.economy.Ranks;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.commands.arguments.coordinates.BlockPosArgument;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.players.GameProfileCache;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * /tycoon                       your balance
 * /tycoon pay &lt;player&gt; &lt;amount&gt;  send money
 * /tycoon top                   lifetime earnings leaderboard
 * /tycoon admin give|take|set|setlifetime &lt;player&gt; &lt;amount&gt; | reset &lt;player&gt;   (op level 2)
 * /tycoon admin open &lt;player&gt; &lt;pos&gt;          use a block for a player (opens its screen; for testing)
 * /tycoon admin interact &lt;player&gt; &lt;entity&gt;   talk to an NPC for a player (opens its screen; for testing)
 * /tycoon admin form &lt;pos&gt; &lt;face&gt;            form a multiblock as the wrench would (testing)
 * /tycoon admin fill &lt;player&gt; &lt;recipe&gt; [max]  fill the player's open machine with a recipe, like JEI's "+" (testing)
 * /tycoon wave start [player] [waves]           call a horde of armed undead on a player (op)
 * /tycoon wave stop | status                    end every horde / list them (op)
 * /tycoon wave test &lt;pos&gt; &lt;wave&gt;               spawn one wave's enemies at a spot, no players needed (op, testing)
 */
public final class TycoonCommand {
    private TycoonCommand() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("tycoon")
                .executes(ctx -> balance(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                .then(Commands.literal("balance")
                        .executes(ctx -> balance(ctx.getSource(), ctx.getSource().getPlayerOrException()))
                        .then(Commands.argument("player", EntityArgument.player())
                                .requires(src -> src.hasPermission(2))
                                .executes(ctx -> balance(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                .then(Commands.literal("pay")
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.01D))
                                        .executes(ctx -> pay(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                DoubleArgumentType.getDouble(ctx, "amount"))))))
                .then(Commands.literal("top").executes(ctx -> top(ctx.getSource())))
                .then(Commands.literal("wave")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("start")
                                .executes(ctx -> waveStart(ctx.getSource(), ctx.getSource().getPlayerOrException(),
                                        com.tacztycoon.config.TycoonConfig.COMMON.hordeWaves.get()))
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> waveStart(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                com.tacztycoon.config.TycoonConfig.COMMON.hordeWaves.get()))
                                        .then(Commands.argument("waves", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 20))
                                                .executes(ctx -> waveStart(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "waves"))))))
                        .then(Commands.literal("stop")
                                .executes(ctx -> {
                                    int n = com.tacztycoon.wave.WaveManager.stopAll();
                                    ctx.getSource().sendSuccess(() -> Component.translatable("command.tacztycoon.wave_stopped", n), true);
                                    return n;
                                }))
                        .then(Commands.literal("status")
                                .executes(ctx -> {
                                    var waves = com.tacztycoon.wave.WaveManager.active();
                                    ctx.getSource().sendSuccess(() -> Component.translatable("command.tacztycoon.wave_status", waves.size()), false);
                                    for (var w : waves) {
                                        ctx.getSource().sendSuccess(() -> Component.translatable("command.tacztycoon.wave_status_line",
                                                w.wave(), w.maxWaves(), w.remaining()), false);
                                    }
                                    return waves.size();
                                }))
                        .then(Commands.literal("shots").executes(ctx -> shots(ctx.getSource())))
                        .then(Commands.literal("test")
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .then(Commands.argument("wave", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 20))
                                                .executes(ctx -> com.tacztycoon.wave.WaveManager.test(ctx.getSource().getLevel(),
                                                        BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                                        com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(ctx, "wave"))))))
                        .then(Commands.literal("vehicle")
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .then(Commands.argument("type", com.mojang.brigadier.arguments.StringArgumentType.word())
                                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                        java.util.Arrays.stream(com.tacztycoon.vehicle.VehicleType.values()).map(t -> t.id), b))
                                                .executes(ctx -> {
                                                    var t = com.tacztycoon.vehicle.VehicleType.byId(
                                                            com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "type"));
                                                    if (t == null) {
                                                        return 0;
                                                    }
                                                    var v = com.tacztycoon.wave.WaveManager.testVehicle(ctx.getSource().getLevel(),
                                                            BlockPosArgument.getLoadedBlockPos(ctx, "pos"), t);
                                                    return v == null ? 0 : 1;
                                                })))))
                .then(Commands.literal("admin")
                        .requires(src -> src.hasPermission(2))
                        .then(adminOp("give"))
                        .then(adminOp("take"))
                        .then(adminOp("set"))
                        .then(adminOp("setlifetime"))
                        .then(Commands.literal("audit").executes(ctx -> com.tacztycoon.compat.PackAudit.run(ctx.getSource())))
                        .then(Commands.literal("quests")
                                .then(Commands.literal("check").executes(ctx -> {
                                    int n = com.tacztycoon.quest.QuestRegistry.INSTANCE.validate(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.literal("Quest book: " + n + " problems"), false);
                                    return n;
                                }))
                                .then(Commands.literal("reset").then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> {
                                            com.tacztycoon.quest.QuestManager.reset(EntityArgument.getPlayer(ctx, "player"));
                                            ctx.getSource().sendSuccess(() -> Component.literal("Quests reset"), true);
                                            return 1;
                                        })))
                                .then(Commands.literal("complete").then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("quest", com.mojang.brigadier.arguments.StringArgumentType.greedyString())
                                                .executes(ctx -> {
                                                    String q = com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "quest");
                                                    boolean ok = com.tacztycoon.quest.QuestManager.forceComplete(EntityArgument.getPlayer(ctx, "player"), q);
                                                    ctx.getSource().sendSuccess(() -> Component.literal(ok ? "Completed " + q : "No quest " + q), true);
                                                    return ok ? 1 : 0;
                                                })))))
                        .then(Commands.literal("event")
                                .then(Commands.literal("list").executes(ctx -> {
                                    for (String line : com.tacztycoon.worldevent.WorldEventManager.describe(ctx.getSource().getServer())) {
                                        ctx.getSource().sendSuccess(() -> Component.literal(line), false);
                                        com.tacztycoon.TaczTycoon.LOGGER.info("TaCZ Tycoon world events: {}", line);
                                    }
                                    return 1;
                                }))
                                .then(Commands.literal("clear").executes(ctx -> {
                                    int n = com.tacztycoon.worldevent.WorldEventManager.clearAll(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.literal("Called off " + n + " world events"), true);
                                    return n;
                                }))
                                .then(Commands.literal("next").executes(ctx -> {
                                    com.tacztycoon.worldevent.WorldEventManager.skipWait(ctx.getSource().getServer());
                                    ctx.getSource().sendSuccess(() -> Component.literal("The next world event is due now"), true);
                                    return 1;
                                }))
                                .then(Commands.literal("start")
                                        .then(Commands.argument("type", com.mojang.brigadier.arguments.StringArgumentType.word())
                                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                        java.util.Arrays.stream(com.tacztycoon.worldevent.WorldEventType.values()).map(t -> t.id), b))
                                                .then(Commands.argument("player", EntityArgument.player())
                                                        .executes(ctx -> startEvent(ctx.getSource(),
                                                                com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "type"),
                                                                EntityArgument.getPlayer(ctx, "player").blockPosition(), null)))))
                                .then(Commands.literal("at")
                                        .then(Commands.argument("type", com.mojang.brigadier.arguments.StringArgumentType.word())
                                                .suggests((c, b) -> net.minecraft.commands.SharedSuggestionProvider.suggest(
                                                        java.util.Arrays.stream(com.tacztycoon.worldevent.WorldEventType.values()).map(t -> t.id), b))
                                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                        .executes(ctx -> startEvent(ctx.getSource(),
                                                                com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "type"),
                                                                BlockPosArgument.getLoadedBlockPos(ctx, "pos"), BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))))
                        .then(Commands.literal("support")
                                .then(Commands.argument("kind", com.mojang.brigadier.arguments.StringArgumentType.word())
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(ctx -> support(ctx.getSource(),
                                                        com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "kind"),
                                                        BlockPosArgument.getLoadedBlockPos(ctx, "pos"))))))
                        .then(Commands.literal("uav")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> com.tacztycoon.support.FireSupport.uav(EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("fog")
                                .then(Commands.literal("on").executes(ctx -> fog(ctx.getSource(), Boolean.TRUE)))
                                .then(Commands.literal("off").executes(ctx -> fog(ctx.getSource(), Boolean.FALSE)))
                                .then(Commands.literal("auto").executes(ctx -> fog(ctx.getSource(), null))))
                        .then(Commands.literal("breach")
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .executes(ctx -> com.tacztycoon.wave.WaveManager.breachTest(ctx.getSource().getLevel(),
                                                BlockPosArgument.getLoadedBlockPos(ctx, "pos")) != null ? 1 : 0)))
                        .then(Commands.literal("finale")
                                .then(Commands.literal("start")
                                        .then(Commands.argument("player", EntityArgument.player())
                                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                        .executes(ctx -> finale(ctx.getSource(), "start", EntityArgument.getPlayer(ctx, "player"),
                                                                BlockPosArgument.getLoadedBlockPos(ctx, "pos"))))))
                                .then(Commands.literal("heli")
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(ctx -> finale(ctx.getSource(), "heli", null, BlockPosArgument.getLoadedBlockPos(ctx, "pos")))))
                                .then(Commands.literal("dawn").executes(ctx -> finale(ctx.getSource(), "dawn", null, null)))
                                .then(Commands.literal("board").executes(ctx -> finale(ctx.getSource(), "board", null, null)))
                                .then(Commands.literal("status").executes(ctx -> finale(ctx.getSource(), "status", null, null))))
                        .then(Commands.literal("reset")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> reset(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("open")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(ctx -> open(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        BlockPosArgument.getLoadedBlockPos(ctx, "pos"))))))
                        .then(Commands.literal("stash")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> stash(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("wear")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> wear(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("reload")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> reload(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("gunammo")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> gunAmmo(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("interact")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("target", EntityArgument.entity())
                                                .executes(ctx -> interact(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        EntityArgument.getEntity(ctx, "target"))))))
                        .then(Commands.literal("form")
                                .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                        .then(Commands.argument("face", com.mojang.brigadier.arguments.StringArgumentType.word())
                                                .executes(ctx -> form(ctx.getSource(), BlockPosArgument.getLoadedBlockPos(ctx, "pos"),
                                                        com.mojang.brigadier.arguments.StringArgumentType.getString(ctx, "face"))))))
                        .then(Commands.literal("fill")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("recipe", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                                .executes(ctx -> fill(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx, "recipe"), false))
                                                .then(Commands.literal("max")
                                                        .executes(ctx -> fill(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                                net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx, "recipe"), true))))))));
    }

    /** Operation Last Stand, for testing and for server admins. */
    private static int startEvent(CommandSourceStack src, String type, BlockPos around, BlockPos exact) {
        com.tacztycoon.worldevent.WorldEventType t = com.tacztycoon.worldevent.WorldEventType.byId(type);
        if (t == null) {
            src.sendFailure(Component.literal("Unknown event " + type));
            return 0;
        }
        if (t == com.tacztycoon.worldevent.WorldEventType.CRASH_SITE) {
            src.sendFailure(Component.literal("Helicopter crashes are a structure now: /place structure tacztycoon:crash_site"));
            return 0;
        }
        var ev = com.tacztycoon.worldevent.WorldEventManager.start(src.getServer().overworld(), t, around, exact);
        if (ev == null) {
            src.sendFailure(Component.literal("No site found for a " + type));
            return 0;
        }
        src.sendSuccess(() -> Component.literal("Started a " + type + " at " + ev.pos.toShortString()), true);
        return 1;
    }

    private static int finale(CommandSourceStack source, String what, ServerPlayer player, BlockPos pos) {
        MinecraftServer server = source.getServer();
        com.tacztycoon.finale.FinaleData d = com.tacztycoon.finale.FinaleManager.data(server);
        String out;
        switch (what) {
            case "start" -> out = com.tacztycoon.finale.FinaleManager.testStart(player, pos) ? "Final siege started" : "A siege is already running";
            case "heli" -> {
                com.tacztycoon.finale.FinaleManager.testHeli(server, pos);
                out = "Evac helicopter called to " + pos.toShortString();
            }
            case "dawn" -> {
                net.minecraft.server.level.ServerLevel level = server.overworld();
                long t = level.getDayTime();
                long tod = t % 24000L;
                level.setDayTime(t - tod + 23300L + (tod > 23300L ? 24000L : 0L));
                out = "Dawn";
            }
            case "board" -> out = "Boarded: " + com.tacztycoon.finale.FinaleManager.testBoard(server);
            default -> out = "Finale phase " + d.phase + ", landing zone " + (d.lz == null ? "none" : d.lz.toShortString())
                    + ", evacuated " + d.evacuated + " (" + d.evacuees.size() + " players)";
        }
        String msg = out;
        com.tacztycoon.TaczTycoon.LOGGER.info("TaCZ Tycoon finale: {}", msg);
        source.sendSuccess(() -> Component.literal(msg), true);
        return 1;
    }

    /** What the Gunsmith Wrench does to the middle Arms Machinery block of a frame (for testing). */
    private static int form(CommandSourceStack source, net.minecraft.core.BlockPos pos, String face) {
        net.minecraft.core.Direction dir = net.minecraft.core.Direction.byName(face);
        Component problem = dir == null ? Component.literal("bad face " + face)
                : com.tacztycoon.multiblock.MultiblockStructure.tryForm(source.getLevel(), pos, dir);
        String text = "Multiblock form at " + pos.toShortString() + ": " + (problem == null ? "formed" : problem.getString());
        source.sendSuccess(() -> Component.literal(text), true);
        return problem == null ? 1 : 0;
    }

    /** What JEI's "+" button does, from the server side: fill the player's open machine with a recipe (for testing). */
    private static int fill(CommandSourceStack source, ServerPlayer player, net.minecraft.resources.ResourceLocation id, boolean max) {
        var recipe = source.getServer().getRecipeManager().byKey(id).orElse(null);
        boolean ok = recipe instanceof com.tacztycoon.recipe.MachineRecipe r
                && player.containerMenu instanceof com.tacztycoon.machine.MachineMenu menu
                && com.tacztycoon.machine.MachineFill.apply(player, menu, r, max);
        String text = "Machine fill " + id + (ok ? ": done" : ": failed");
        source.sendSuccess(() -> Component.literal(text), true);
        return ok ? 1 : 0;
    }

    /** How many armed undead are loaded, how many have a gun drawn and how many rounds they have fired (for testing). */
    private static int shots(CommandSourceStack source) {
        int loaded = 0;
        int armed = 0;
        int shots = 0;
        StringBuilder guns = new StringBuilder();
        for (net.minecraft.server.level.ServerLevel level : source.getServer().getAllLevels()) {
            for (net.minecraft.world.entity.Entity e : level.getAllEntities()) {
                if (e instanceof com.tacztycoon.entity.enemy.TycoonEnemy mob) {
                    loaded++;
                    if (mob.hasGun()) {
                        armed++;
                    }
                    shots += mob.shots();
                    if (guns.length() < 400) {
                        guns.append(' ').append(mob.kind().id).append('=')
                                .append(com.tacztycoon.compat.TaczCompat.gunId(mob.getMainHandItem())).append('/').append(mob.shots());
                    }
                }
            }
        }
        int fired = shots;
        String text = "Armed undead: " + loaded + " loaded, " + armed + " armed, " + shots + " shots fired;" + guns;
        source.sendSuccess(() -> Component.literal(text), true);
        return fired;
    }

    private static int waveStart(CommandSourceStack source, ServerPlayer player, int waves) {
        var w = com.tacztycoon.wave.WaveManager.start(player, waves, false);
        if (w == null) {
            source.sendFailure(Component.translatable("command.tacztycoon.wave_busy", player.getDisplayName()));
            return 0;
        }
        source.sendSuccess(() -> Component.translatable("command.tacztycoon.wave_started", waves, player.getDisplayName()), true);
        return 1;
    }

    private static LiteralArgumentBuilder<CommandSourceStack> adminOp(String op) {
        return Commands.literal(op)
                .then(Commands.argument("player", EntityArgument.player())
                        .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.0D))
                                .executes(ctx -> admin(ctx.getSource(), op, EntityArgument.getPlayer(ctx, "player"),
                                        DoubleArgumentType.getDouble(ctx, "amount")))));
    }

    private static int balance(CommandSourceStack source, ServerPlayer player) {
        Bank.Account a = Bank.get(source.getServer()).account(player.getUUID());
        int rank = Ranks.rankFor(a.lifetime);
        source.sendSuccess(() -> Component.translatable("command.tacztycoon.balance", player.getDisplayName(),
                Money.format(a.balance), Money.format(a.lifetime), Ranks.name(rank)).withStyle(ChatFormatting.GOLD), false);
        return (int) Math.min(Integer.MAX_VALUE, a.balance / 100L);
    }

    private static int pay(CommandSourceStack source, ServerPlayer target, double amount) throws CommandSyntaxException {
        ServerPlayer sender = source.getPlayerOrException();
        if (sender.getUUID().equals(target.getUUID())) {
            source.sendFailure(Component.translatable("command.tacztycoon.pay_self"));
            return 0;
        }
        long cents = Money.toCents(amount);
        Bank bank = Bank.get(source.getServer());
        if (!bank.withdraw(sender.getUUID(), cents)) {
            source.sendFailure(Component.translatable("message.tacztycoon.not_enough_money", Money.format(cents)));
            return 0;
        }
        bank.deposit(target.getUUID(), cents, false);
        source.sendSuccess(() -> Component.translatable("command.tacztycoon.paid", Money.format(cents), target.getDisplayName())
                .withStyle(ChatFormatting.GREEN), false);
        target.sendSystemMessage(Component.translatable("command.tacztycoon.received", Money.format(cents), sender.getDisplayName())
                .withStyle(ChatFormatting.GREEN));
        EconomyService.sync(sender);
        EconomyService.sync(target);
        return 1;
    }

    private static int top(CommandSourceStack source) {
        MinecraftServer server = source.getServer();
        List<Map.Entry<UUID, Bank.Account>> list = new ArrayList<>(Bank.get(server).all().entrySet());
        list.sort((a, b) -> Long.compare(b.getValue().lifetime, a.getValue().lifetime));
        source.sendSuccess(() -> Component.translatable("command.tacztycoon.top_header").withStyle(ChatFormatting.GOLD), false);
        GameProfileCache cache = server.getProfileCache();
        for (int i = 0; i < Math.min(10, list.size()); i++) {
            UUID id = list.get(i).getKey();
            long lifetime = list.get(i).getValue().lifetime;
            String name = cache == null ? id.toString().substring(0, 8)
                    : cache.get(id).map(GameProfile::getName).orElse(id.toString().substring(0, 8));
            final int place = i + 1;
            source.sendSuccess(() -> Component.translatable("command.tacztycoon.top_line", place, name, Money.format(lifetime)), false);
        }
        return list.size();
    }

    private static int admin(CommandSourceStack source, String op, ServerPlayer target, double amount) {
        Bank bank = Bank.get(source.getServer());
        Bank.Account a = bank.account(target.getUUID());
        long cents = Money.toCents(amount);
        switch (op) {
            case "give" -> bank.deposit(target.getUUID(), cents, false);
            case "take" -> bank.set(target.getUUID(), Math.max(0L, a.balance - cents), a.lifetime);
            case "set" -> bank.set(target.getUUID(), cents, a.lifetime);
            case "setlifetime" -> bank.set(target.getUUID(), a.balance, cents);
            default -> {
                return 0;
            }
        }
        Bank.Account after = bank.account(target.getUUID());
        source.sendSuccess(() -> Component.translatable("command.tacztycoon.admin_done", target.getDisplayName(),
                Money.format(after.balance), Money.format(after.lifetime)), true);
        EconomyService.sync(target);
        return 1;
    }

    /** Puts the player's off-hand item into the first carried item with an inventory (a backpack), for testing. */
    private static int stash(CommandSourceStack source, ServerPlayer player) {
        net.minecraft.world.item.ItemStack held = player.getOffhandItem();
        if (held.isEmpty()) {
            source.sendFailure(Component.literal("Nothing in the off hand"));
            return 0;
        }
        var inv = player.getInventory();
        java.util.List<net.minecraft.world.item.ItemStack> bags = new java.util.ArrayList<>(inv.items);
        bags.addAll(inv.armor);
        bags.addAll(com.tacztycoon.compat.CuriosCompat.worn(player));
        for (net.minecraft.world.item.ItemStack bag : bags) {
            var h = bag.isEmpty() || bag == held ? null
                    : bag.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER).resolve().orElse(null);
            if (h == null) {
                continue;
            }
            int before = held.getCount();
            net.minecraft.world.item.ItemStack left = net.minecraftforge.items.ItemHandlerHelper.insertItem(h, held.copy(), false);
            player.setItemInHand(InteractionHand.OFF_HAND, left);
            int n = before - left.getCount();
            String bagName = bag.getHoverName().getString();
            com.tacztycoon.TaczTycoon.LOGGER.info("TaCZ Tycoon: stashed {} into {} for {}", n, bagName, player.getScoreboardName());
            source.sendSuccess(() -> Component.literal("Stashed " + n + " into " + bagName), false);
            return n > 0 ? 1 : 0;
        }
        source.sendFailure(Component.literal("No backpack (no carried item with an inventory)"));
        return 0;
    }

    /** Puts the first backpack in the player's inventory on their back (the Curios back slot), for testing. */
    /** Test helper: logs the rounds in the gun in hand and the loose rounds in the pockets. */
    private static int gunAmmo(CommandSourceStack source, ServerPlayer player) {
        var tag = player.getMainHandItem().getTag();
        int gun = tag == null ? 0 : tag.getInt("GunCurrentAmmoCount");
        var rounds = net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation("tacz", "ammo"));
        int pockets = 0;
        var inv = player.getInventory();
        for (int i = 0; i < inv.getContainerSize(); i++) {
            if (rounds != null && inv.getItem(i).is(rounds)) {
                pockets += inv.getItem(i).getCount();
            }
        }
        final int g = gun, pk = pockets;
        com.tacztycoon.TaczTycoon.LOGGER.info("TaCZ Tycoon: {} has {} rounds in the gun and {} loose in the pockets", player.getScoreboardName(), g, pk);
        source.sendSuccess(() -> Component.literal(g + " in the gun, " + pk + " in the pockets"), false);
        return 1;
    }

    /** Test helper: starts a TaCZ reload of the gun in the player's hand on the server, as pressing the reload key does. */
    private static int reload(CommandSourceStack source, ServerPlayer player) {
        try {
            Class<?> op = Class.forName("com.tacz.guns.api.entity.IGunOperator");
            Object o = op.getMethod("fromLivingEntity", net.minecraft.world.entity.LivingEntity.class).invoke(null, player);
            op.getMethod("reload").invoke(o);
        } catch (ReflectiveOperationException | RuntimeException | LinkageError e) {
            source.sendFailure(Component.literal("TaCZ reload not found: " + e.getMessage()));
            return 0;
        }
        var tag = player.getMainHandItem().getTag();
        com.tacztycoon.TaczTycoon.LOGGER.info("TaCZ Tycoon: {} starts a reload with {} rounds in the gun (test)", player.getScoreboardName(),
                tag == null ? 0 : tag.getInt("GunCurrentAmmoCount"));
        source.sendSuccess(() -> Component.literal("Reloading"), false);
        return 1;
    }

    private static int wear(CommandSourceStack source, ServerPlayer player) {
        var inv = player.getInventory();
        for (int i = 0; i < inv.items.size(); i++) {
            net.minecraft.world.item.ItemStack bag = inv.items.get(i);
            if (bag.isEmpty() || bag.getItem() instanceof com.tacztycoon.item.AmmoPouchItem || com.tacztycoon.turret.TurretAmmo.isAmmo(bag)
                    || com.tacztycoon.compat.TaczCompat.isGun(bag)
                    || !bag.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER).isPresent()) {
                continue;
            }
            net.minecraft.world.item.ItemStack worn = bag.copy();
            if (com.tacztycoon.compat.CuriosCompat.wear(player, "back", worn)) {
                inv.items.set(i, net.minecraft.world.item.ItemStack.EMPTY);
                String name = worn.getHoverName().getString();
                com.tacztycoon.TaczTycoon.LOGGER.info("TaCZ Tycoon: {} wears {} on the back", player.getScoreboardName(), name);
                source.sendSuccess(() -> Component.literal(player.getScoreboardName() + " wears " + name + " on the back"), false);
                return 1;
            }
            source.sendFailure(Component.literal("Could not put " + bag.getHoverName().getString() + " in a Curios back slot"));
            return 0;
        }
        source.sendFailure(Component.literal("No backpack in the inventory"));
        return 0;
    }

    private static int open(CommandSourceStack source, ServerPlayer player, BlockPos pos) {
        player.closeContainer();
        BlockState state = player.serverLevel().getBlockState(pos);
        if (com.tacztycoon.tablet.MachineIndex.tracked(state)) {
            com.tacztycoon.tablet.MachineIndex.get(player.server).claim(player.serverLevel(), pos, player.getUUID());
        }
        InteractionResult r = state.use(player.serverLevel(), player, InteractionHand.MAIN_HAND,
                new BlockHitResult(Vec3.atCenterOf(pos), Direction.UP, pos, false));
        source.sendSuccess(() -> Component.literal("Used " + state.getBlock().getName().getString() + " for "
                + player.getGameProfile().getName() + ": " + r), false);
        return r.consumesAction() ? 1 : 0;
    }

    private static int interact(CommandSourceStack source, ServerPlayer player, Entity target) {
        player.closeContainer();
        InteractionResult r = player.interactOn(target, InteractionHand.MAIN_HAND);
        source.sendSuccess(() -> Component.literal("Interacted with " + target.getName().getString() + ": " + r), false);
        return r.consumesAction() ? 1 : 0;
    }

    private static int reset(CommandSourceStack source, ServerPlayer target) {
        Bank bank = Bank.get(source.getServer());
        bank.reset(target.getUUID());
        EconomyService.onLogin(target);
        Bank.Account after = bank.account(target.getUUID());
        source.sendSuccess(() -> Component.translatable("command.tacztycoon.admin_done", target.getDisplayName(),
                Money.format(after.balance), Money.format(after.lifetime)), true);
        return 1;
    }

    private static int support(CommandSourceStack src, String kind, net.minecraft.core.BlockPos pos) {
        com.tacztycoon.item.GrenadeItem.Kind k;
        try {
            k = com.tacztycoon.item.GrenadeItem.Kind.valueOf(kind.toUpperCase(java.util.Locale.ROOT));
        } catch (IllegalArgumentException e) {
            k = null;
        }
        if (k == null || !k.isMarker()) {
            src.sendFailure(Component.literal("Fire support kinds: airstrike, artillery, supply"));
            return 0;
        }
        com.tacztycoon.support.FireSupport.call(src.getLevel(), k, net.minecraft.world.phys.Vec3.atBottomCenterOf(pos), src.getEntity());
        return 1;
    }

    private static int fog(CommandSourceStack src, @javax.annotation.Nullable Boolean on) {
        com.tacztycoon.nightops.DeadFog.force(src.getServer(), on);
        src.sendSuccess(() -> Component.literal("Dead Fog: " + (on == null ? "auto" : on ? "on" : "off")), true);
        return 1;
    }
}
