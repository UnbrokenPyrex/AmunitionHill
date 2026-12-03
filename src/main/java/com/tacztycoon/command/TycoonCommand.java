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
                .then(Commands.literal("admin")
                        .requires(src -> src.hasPermission(2))
                        .then(adminOp("give"))
                        .then(adminOp("take"))
                        .then(adminOp("set"))
                        .then(adminOp("setlifetime"))
                        .then(Commands.literal("reset")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> reset(ctx.getSource(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("open")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("pos", BlockPosArgument.blockPos())
                                                .executes(ctx -> open(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        BlockPosArgument.getLoadedBlockPos(ctx, "pos"))))))
                        .then(Commands.literal("interact")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("target", EntityArgument.entity())
                                                .executes(ctx -> interact(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                        EntityArgument.getEntity(ctx, "target"))))))));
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

    private static int open(CommandSourceStack source, ServerPlayer player, BlockPos pos) {
        player.closeContainer();
        BlockState state = player.serverLevel().getBlockState(pos);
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
}
