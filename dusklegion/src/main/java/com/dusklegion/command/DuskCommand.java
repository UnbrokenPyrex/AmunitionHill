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
                        .then(Commands.literal("umbra").then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                            ServerPlayer sp = EntityArgument.getPlayer(ctx, "player");
                            Profile p = DuskData.profile(sp.server, sp.getUUID());
                            p.umbra = p.maxUmbra();
                            Ascension.sync(sp);
                            return 1;
                        })))));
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
