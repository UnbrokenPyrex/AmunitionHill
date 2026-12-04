package com.tacztycoon.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.DoubleArgumentType;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.tacztycoon.advancement.TycoonTrigger;
import com.tacztycoon.config.TycoonConfig;
import com.tacztycoon.economy.Bank;
import com.tacztycoon.economy.Companies;
import com.tacztycoon.economy.EconomyService;
import com.tacztycoon.economy.Money;
import com.tacztycoon.market.MarketMenu;
import com.tacztycoon.orders.OrderBoardMenu;
import com.tacztycoon.orders.Orders;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;
import java.util.UUID;

/**
 * /tycoon company [create|invite|join|leave|kick|deposit|withdraw|share|disband|list]  shared company accounts
 * /tycoon market [sell &lt;price&gt;]       the player market
 * /tycoon orders [handin &lt;n&gt;]          delivery orders
 * /tycoon prestige [confirm]          trade the top rank for a permanent sales bonus
 * /tycoon admin orders &lt;player&gt; force &lt;item&gt; &lt;amount&gt; | perk &lt;player&gt; &lt;perk&gt; &lt;level&gt;   (testing, op)
 */
public final class BusinessCommands {
    private BusinessCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> d) {
        d.register(Commands.literal("tycoon")
                .then(Commands.literal("prestige")
                        .executes(ctx -> prestige(ctx.getSource().getPlayerOrException(), false))
                        .then(Commands.literal("confirm").executes(ctx -> prestige(ctx.getSource().getPlayerOrException(), true))))
                .then(Commands.literal("orders")
                        .executes(ctx -> {
                            OrderBoardMenu.open(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.literal("list").executes(ctx -> listOrders(ctx.getSource().getPlayerOrException())))
                        .then(Commands.literal("handin")
                                .then(Commands.argument("order", IntegerArgumentType.integer(1, 9))
                                        .executes(ctx -> handIn(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "order"))))))
                .then(Commands.literal("market")
                        .executes(ctx -> {
                            MarketMenu.open(ctx.getSource().getPlayerOrException());
                            return 1;
                        })
                        .then(Commands.literal("sell")
                                .then(Commands.argument("price", DoubleArgumentType.doubleArg(0.01D, 1.0E9D))
                                        .executes(ctx -> sell(ctx.getSource().getPlayerOrException(), DoubleArgumentType.getDouble(ctx, "price"))))))
                .then(Commands.literal("company")
                        .executes(ctx -> info(ctx.getSource().getPlayerOrException()))
                        .then(Commands.literal("list").executes(ctx -> listCompanies(ctx.getSource())))
                        .then(Commands.literal("create")
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(ctx -> create(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "name")))))
                        .then(Commands.literal("invite")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> invite(ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("join")
                                .then(Commands.argument("name", StringArgumentType.greedyString())
                                        .executes(ctx -> join(ctx.getSource().getPlayerOrException(), StringArgumentType.getString(ctx, "name")))))
                        .then(Commands.literal("leave").executes(ctx -> leave(ctx.getSource().getPlayerOrException())))
                        .then(Commands.literal("kick")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> kick(ctx.getSource().getPlayerOrException(), EntityArgument.getPlayer(ctx, "player")))))
                        .then(Commands.literal("deposit")
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.01D))
                                        .executes(ctx -> deposit(ctx.getSource().getPlayerOrException(), DoubleArgumentType.getDouble(ctx, "amount")))))
                        .then(Commands.literal("withdraw")
                                .then(Commands.argument("amount", DoubleArgumentType.doubleArg(0.01D))
                                        .executes(ctx -> withdraw(ctx.getSource().getPlayerOrException(), DoubleArgumentType.getDouble(ctx, "amount")))))
                        .then(Commands.literal("share")
                                .then(Commands.argument("percent", IntegerArgumentType.integer(0, 50))
                                        .executes(ctx -> share(ctx.getSource().getPlayerOrException(), IntegerArgumentType.getInteger(ctx, "percent")))))
                        .then(Commands.literal("disband").executes(ctx -> disband(ctx.getSource().getPlayerOrException()))))
                .then(Commands.literal("admin")
                        .requires(src -> src.hasPermission(2))
                        .then(Commands.literal("orders")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.literal("force")
                                                .then(Commands.argument("item", net.minecraft.commands.arguments.ResourceLocationArgument.id())
                                                        .then(Commands.argument("amount", IntegerArgumentType.integer(1, 10000))
                                                                .executes(ctx -> forceOrder(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                                        net.minecraft.commands.arguments.ResourceLocationArgument.getId(ctx, "item"),
                                                                        IntegerArgumentType.getInteger(ctx, "amount"))))))))
                        .then(Commands.literal("claim")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("from", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                .then(Commands.argument("to", net.minecraft.commands.arguments.coordinates.BlockPosArgument.blockPos())
                                                        .executes(ctx -> claim(ctx.getSource(), EntityArgument.getPlayer(ctx, "player"),
                                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "from"),
                                                                net.minecraft.commands.arguments.coordinates.BlockPosArgument.getLoadedBlockPos(ctx, "to")))))))
                        .then(Commands.literal("perk")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("perk", StringArgumentType.word())
                                                .then(Commands.argument("level", IntegerArgumentType.integer(0, 3))
                                                        .executes(ctx -> {
                                                            ServerPlayer p = EntityArgument.getPlayer(ctx, "player");
                                                            Bank.get(p.server).setPerk(p.getUUID(), StringArgumentType.getString(ctx, "perk"),
                                                                    IntegerArgumentType.getInteger(ctx, "level"));
                                                            EconomyService.sync(p);
                                                            ctx.getSource().sendSuccess(() -> Component.literal("Perk set"), true);
                                                            return 1;
                                                        })))))));
    }

    private static void say(ServerPlayer p, Component c, ChatFormatting color) {
        p.sendSystemMessage(c.copy().withStyle(color));
    }

    // ------------------------------------------------------------------ prestige, orders, market

    private static int prestige(ServerPlayer p, boolean confirm) {
        Component problem = EconomyService.prestige(p, confirm);
        if (problem != null) {
            Component msg = problem;
            if (!confirm && problem.getContents() instanceof net.minecraft.network.chat.contents.TranslatableContents t
                    && t.getKey().endsWith("prestige_confirm")) {
                msg = problem.copy().withStyle(st -> st.withClickEvent(new ClickEvent(ClickEvent.Action.SUGGEST_COMMAND, "/tycoon prestige confirm")));
            }
            say(p, msg, ChatFormatting.YELLOW);
            return 0;
        }
        return 1;
    }

    private static int listOrders(ServerPlayer p) {
        List<Orders.Order> list = Orders.get(p.server).refresh(p.server, p.getUUID());
        long day = Orders.today(p.server);
        say(p, Component.translatable("command.tacztycoon.orders_header", list.size()), ChatFormatting.GOLD);
        int i = 1;
        for (Orders.Order o : list) {
            say(p, Component.translatable("command.tacztycoon.orders_line", i++, o.title(), o.delivered, o.amount, Money.format(o.reward), o.due - day),
                    ChatFormatting.YELLOW);
        }
        return list.size();
    }

    private static int handIn(ServerPlayer p, int n) {
        List<Orders.Order> list = Orders.get(p.server).refresh(p.server, p.getUUID());
        if (n > list.size()) {
            say(p, Component.translatable("command.tacztycoon.no_such_order", n), ChatFormatting.RED);
            return 0;
        }
        return OrderBoardMenu.handIn(p, list.get(n - 1));
    }

    private static int sell(ServerPlayer p, double price) {
        Component problem = MarketMenu.list(p, Money.toCents(price));
        if (problem != null) {
            say(p, problem, ChatFormatting.RED);
            return 0;
        }
        return 1;
    }

    private static int forceOrder(CommandSourceStack src, ServerPlayer p, net.minecraft.resources.ResourceLocation itemId, int amount) {
        Item item = ForgeRegistries.ITEMS.getValue(itemId);
        if (item == null) {
            src.sendFailure(Component.literal("Unknown item " + itemId));
            return 0;
        }
        Orders.Order o = Orders.get(p.server).force(p.server, p.getUUID(), item, amount);
        src.sendSuccess(() -> Component.literal("Order set: " + amount + " x " + itemId + " for " + Money.format(o.reward)), true);
        return 1;
    }

    /** Makes a player the owner of every Tycoon block in a box (it then shows on their Tycoon Tablet). */
    private static int claim(CommandSourceStack src, ServerPlayer p, net.minecraft.core.BlockPos from, net.minecraft.core.BlockPos to) {
        long volume = (long) (Math.abs(from.getX() - to.getX()) + 1) * (Math.abs(from.getY() - to.getY()) + 1) * (Math.abs(from.getZ() - to.getZ()) + 1);
        if (volume > 262144L) {
            src.sendFailure(Component.literal("Too big (" + volume + " blocks, max 262144)"));
            return 0;
        }
        var level = src.getLevel();
        var index = com.tacztycoon.tablet.MachineIndex.get(src.getServer());
        int n = 0;
        for (net.minecraft.core.BlockPos pos : net.minecraft.core.BlockPos.betweenClosed(from, to)) {
            if (com.tacztycoon.tablet.MachineIndex.tracked(level.getBlockState(pos))) {
                index.set(level, pos, p.getUUID());
                n++;
            }
        }
        int count = n;
        src.sendSuccess(() -> Component.literal("Claimed " + count + " Tycoon blocks for " + p.getGameProfile().getName()), true);
        return count;
    }

    // ------------------------------------------------------------------ companies

    private static Companies companies(ServerPlayer p) {
        return Companies.get(p.server);
    }

    private static int info(ServerPlayer p) {
        Companies.Company c = companies(p).of(p.getUUID());
        if (c == null) {
            say(p, Component.translatable("command.tacztycoon.company_none", Money.format(Money.toCents(TycoonConfig.COMMON.companyCost.get()))),
                    ChatFormatting.YELLOW);
            return 0;
        }
        StringBuilder members = new StringBuilder();
        for (UUID m : c.members) {
            ServerPlayer online = p.server.getPlayerList().getPlayer(m);
            String name = online != null ? online.getGameProfile().getName()
                    : p.server.getProfileCache() != null ? p.server.getProfileCache().get(m).map(g -> g.getName()).orElse("?") : "?";
            if (members.length() > 0) {
                members.append(", ");
            }
            members.append(m.equals(c.owner) ? name + "*" : name);
        }
        say(p, Component.translatable("command.tacztycoon.company_info", c.name, Money.format(c.balance), c.share, Money.format(c.earned),
                members.toString()), ChatFormatting.GOLD);
        return 1;
    }

    private static int listCompanies(CommandSourceStack src) {
        var all = Companies.get(src.getServer()).all();
        src.sendSuccess(() -> Component.translatable("command.tacztycoon.company_list", all.size()).withStyle(ChatFormatting.GOLD), false);
        for (Companies.Company c : all) {
            src.sendSuccess(() -> Component.literal(" " + c.name + "  " + Money.format(c.balance) + "  (" + c.members.size() + ")")
                    .withStyle(ChatFormatting.YELLOW), false);
        }
        return all.size();
    }

    private static int create(ServerPlayer p, String name) {
        Companies cs = companies(p);
        if (cs.of(p.getUUID()) != null) {
            say(p, Component.translatable("command.tacztycoon.company_already"), ChatFormatting.RED);
            return 0;
        }
        if (!Companies.validName(name)) {
            say(p, Component.translatable("command.tacztycoon.company_bad_name", Companies.MAX_NAME), ChatFormatting.RED);
            return 0;
        }
        if (cs.byName(name) != null) {
            say(p, Component.translatable("command.tacztycoon.company_taken"), ChatFormatting.RED);
            return 0;
        }
        long cost = Money.toCents(TycoonConfig.COMMON.companyCost.get());
        if (!Bank.get(p.server).withdraw(p.getUUID(), cost)) {
            say(p, Component.translatable("message.tacztycoon.not_enough_money", Money.format(cost)), ChatFormatting.RED);
            return 0;
        }
        Companies.Company c = cs.create(name, p.getUUID());
        p.server.getPlayerList().broadcastSystemMessage(Component.translatable("command.tacztycoon.company_created", p.getDisplayName(), c.name)
                .withStyle(ChatFormatting.GOLD), false);
        TycoonTrigger.fire(p, "company");
        EconomyService.sync(p);
        return 1;
    }

    private static Companies.Company owned(ServerPlayer p) throws CommandSyntaxException {
        Companies.Company c = companies(p).of(p.getUUID());
        if (c == null) {
            throw new net.minecraft.commands.CommandRuntimeException(Component.translatable("command.tacztycoon.company_not_member"));
        }
        if (!c.owner.equals(p.getUUID())) {
            throw new net.minecraft.commands.CommandRuntimeException(Component.translatable("command.tacztycoon.company_not_owner"));
        }
        return c;
    }

    private static int invite(ServerPlayer p, ServerPlayer target) throws CommandSyntaxException {
        Companies.Company c = owned(p);
        c.invites.add(target.getUUID());
        companies(p).setDirty();
        say(p, Component.translatable("command.tacztycoon.company_invited", target.getDisplayName(), c.name), ChatFormatting.GREEN);
        target.sendSystemMessage(Component.translatable("command.tacztycoon.company_invite", p.getDisplayName(), c.name)
                .withStyle(st -> st.withColor(ChatFormatting.AQUA)
                        .withClickEvent(new ClickEvent(ClickEvent.Action.RUN_COMMAND, "/tycoon company join " + c.name))));
        return 1;
    }

    private static int join(ServerPlayer p, String name) {
        Companies cs = companies(p);
        Companies.Company c = cs.byName(name);
        if (c == null) {
            say(p, Component.translatable("command.tacztycoon.company_unknown", name), ChatFormatting.RED);
            return 0;
        }
        if (cs.of(p.getUUID()) != null) {
            say(p, Component.translatable("command.tacztycoon.company_already"), ChatFormatting.RED);
            return 0;
        }
        if (!c.invites.contains(p.getUUID())) {
            say(p, Component.translatable("command.tacztycoon.company_not_invited", c.name), ChatFormatting.RED);
            return 0;
        }
        cs.join(c, p.getUUID());
        for (UUID m : c.members) {
            ServerPlayer online = p.server.getPlayerList().getPlayer(m);
            if (online != null) {
                say(online, Component.translatable("command.tacztycoon.company_joined", p.getDisplayName(), c.name), ChatFormatting.GREEN);
            }
        }
        TycoonTrigger.fire(p, "company");
        EconomyService.syncCompany(p.server, c);
        return 1;
    }

    private static int leave(ServerPlayer p) {
        Companies cs = companies(p);
        Companies.Company c = cs.of(p.getUUID());
        if (c == null) {
            say(p, Component.translatable("command.tacztycoon.company_not_member"), ChatFormatting.RED);
            return 0;
        }
        if (c.owner.equals(p.getUUID()) && c.members.size() == 1 && c.balance > 0) {
            Bank.get(p.server).deposit(p.getUUID(), c.balance, false);
            c.balance = 0;
        }
        Companies.Company still = cs.leave(p.getUUID());
        say(p, Component.translatable("command.tacztycoon.company_left", c.name), ChatFormatting.YELLOW);
        EconomyService.sync(p);
        if (still != null) {
            EconomyService.syncCompany(p.server, still);
        }
        return 1;
    }

    private static int kick(ServerPlayer p, ServerPlayer target) throws CommandSyntaxException {
        Companies.Company c = owned(p);
        if (target.getUUID().equals(p.getUUID()) || !c.members.contains(target.getUUID())) {
            return 0;
        }
        companies(p).leave(target.getUUID());
        say(target, Component.translatable("command.tacztycoon.company_kicked", c.name), ChatFormatting.RED);
        EconomyService.sync(target);
        EconomyService.syncCompany(p.server, c);
        return 1;
    }

    private static int deposit(ServerPlayer p, double amount) {
        Companies.Company c = companies(p).of(p.getUUID());
        if (c == null) {
            say(p, Component.translatable("command.tacztycoon.company_not_member"), ChatFormatting.RED);
            return 0;
        }
        long cents = Money.toCents(amount);
        if (!Bank.get(p.server).withdraw(p.getUUID(), cents)) {
            say(p, Component.translatable("message.tacztycoon.not_enough_money", Money.format(cents)), ChatFormatting.RED);
            return 0;
        }
        c.balance = Money.safeAdd(c.balance, cents);
        companies(p).changed(c);
        say(p, Component.translatable("command.tacztycoon.company_deposited", Money.format(cents), c.name), ChatFormatting.GREEN);
        EconomyService.syncCompany(p.server, c);
        return 1;
    }

    private static int withdraw(ServerPlayer p, double amount) throws CommandSyntaxException {
        Companies.Company c = companies(p).of(p.getUUID());
        if (c == null) {
            say(p, Component.translatable("command.tacztycoon.company_not_member"), ChatFormatting.RED);
            return 0;
        }
        if (!c.owner.equals(p.getUUID()) && !TycoonConfig.COMMON.membersCanWithdraw.get()) {
            say(p, Component.translatable("command.tacztycoon.company_not_owner"), ChatFormatting.RED);
            return 0;
        }
        long cents = Money.toCents(amount);
        if (c.balance < cents) {
            say(p, Component.translatable("command.tacztycoon.company_short", Money.format(c.balance)), ChatFormatting.RED);
            return 0;
        }
        c.balance -= cents;
        companies(p).changed(c);
        Bank.get(p.server).deposit(p.getUUID(), cents, false);
        say(p, Component.translatable("command.tacztycoon.company_withdrew", Money.format(cents), c.name), ChatFormatting.GREEN);
        EconomyService.syncCompany(p.server, c);
        return 1;
    }

    private static int share(ServerPlayer p, int percent) throws CommandSyntaxException {
        Companies.Company c = owned(p);
        c.share = percent;
        companies(p).setDirty();
        for (UUID m : c.members) {
            ServerPlayer online = p.server.getPlayerList().getPlayer(m);
            if (online != null) {
                say(online, Component.translatable("command.tacztycoon.company_share", c.name, percent), ChatFormatting.YELLOW);
            }
        }
        return 1;
    }

    private static int disband(ServerPlayer p) throws CommandSyntaxException {
        Companies.Company c = owned(p);
        Bank.get(p.server).deposit(p.getUUID(), c.balance, false);
        List<UUID> members = List.copyOf(c.members);
        companies(p).disband(c);
        for (UUID m : members) {
            ServerPlayer online = p.server.getPlayerList().getPlayer(m);
            if (online != null) {
                say(online, Component.translatable("command.tacztycoon.company_disbanded", c.name), ChatFormatting.RED);
                EconomyService.sync(online);
            }
        }
        return 1;
    }
}
