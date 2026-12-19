package com.vagouuu.cobblesafari.command;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.vagouuu.cobblesafari.config.ConfigManager;
import com.vagouuu.cobblesafari.session.SafariPayment;
import com.vagouuu.cobblesafari.session.SafariSession;
import com.vagouuu.cobblesafari.session.SessionManager;
import com.vagouuu.cobblesafari.world.HubBuilder;
import com.vagouuu.cobblesafari.world.SafariWorld;
import com.vagouuu.cobblesafari.world.ZoneLayout;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;

import java.util.Optional;

/**
 * /cobblesafari ...
 * <ul>
 *     <li>menu, quests, time, leave - for players (the hub NPCs run menu/quests)</li>
 *     <li>admin grant|end|addtime|hub|rebuildhub|reload|gate - for operators</li>
 * </ul>
 */
public final class SafariCommands {
    private SafariCommands() {
    }

    public static void register(CommandDispatcher<CommandSourceStack> dispatcher) {
        dispatcher.register(Commands.literal("cobblesafari")
                .then(Commands.literal("menu").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    if (!SafariWorld.isSafari(player.level())) {
                        ctx.getSource().sendFailure(Component.translatable("cobblesafari.command.not_in_safari"));
                        return 0;
                    }
                    SessionManager.openGuide(player);
                    return 1;
                }))
                .then(Commands.literal("quests").executes(ctx -> openQuests(ctx.getSource().getPlayerOrException())))
                .then(Commands.literal("extend").executes(ctx ->
                        SessionManager.openExtensionScreen(ctx.getSource().getPlayerOrException()) ? 1 : 0))
                .then(Commands.literal("time").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    Optional<SafariSession> session = SessionManager.session(player);
                    if (session.isEmpty()) {
                        ctx.getSource().sendFailure(Component.translatable("cobblesafari.command.no_session"));
                        return 0;
                    }
                    ctx.getSource().sendSuccess(() -> Component.translatable("cobblesafari.command.time",
                            SessionManager.formatTime(session.get().remainingMs)).withStyle(ChatFormatting.GOLD), false);
                    return 1;
                }))
                .then(Commands.literal("leave").executes(ctx -> {
                    ServerPlayer player = ctx.getSource().getPlayerOrException();
                    if (SessionManager.session(player).isEmpty() || !SafariWorld.isSafari(player.level())) {
                        ctx.getSource().sendFailure(Component.translatable("cobblesafari.command.no_session"));
                        return 0;
                    }
                    SessionManager.endSession(player, true, "left");
                    return 1;
                }))
                .then(Commands.literal("admin").requires(src -> src.hasPermission(2))
                        .then(Commands.literal("grant")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .executes(ctx -> grant(ctx, ConfigManager.config().sessionDurationMinutes))
                                        .then(Commands.argument("minutes", IntegerArgumentType.integer(1, 1440))
                                                .executes(ctx -> grant(ctx, IntegerArgumentType.getInteger(ctx, "minutes"))))))
                        .then(Commands.literal("end")
                                .then(Commands.argument("player", EntityArgument.player()).executes(ctx -> {
                                    ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                    if (SessionManager.session(target).isEmpty()) {
                                        ctx.getSource().sendFailure(Component.translatable("cobblesafari.command.no_session"));
                                        return 0;
                                    }
                                    SessionManager.endSession(target, SafariWorld.isSafari(target.level()), "admin");
                                    return 1;
                                })))
                        .then(Commands.literal("addtime")
                                .then(Commands.argument("player", EntityArgument.player())
                                        .then(Commands.argument("minutes", IntegerArgumentType.integer(-1440, 1440)).executes(ctx -> {
                                            ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
                                            int minutes = IntegerArgumentType.getInteger(ctx, "minutes");
                                            if (!SessionManager.addTime(target, minutes * 60_000L)) {
                                                ctx.getSource().sendFailure(Component.translatable("cobblesafari.command.no_session"));
                                                return 0;
                                            }
                                            ctx.getSource().sendSuccess(() -> Component.translatable("cobblesafari.command.time_added",
                                                    minutes, target.getDisplayName()), true);
                                            return 1;
                                        }))))
                        .then(Commands.literal("gate").executes(ctx -> {
                            SessionManager.openEntryScreen(ctx.getSource().getPlayerOrException());
                            return 1;
                        }))
                        .then(Commands.literal("hub").executes(ctx -> {
                            ServerPlayer player = ctx.getSource().getPlayerOrException();
                            ServerLevel safari = SafariWorld.level(player.server);
                            if (safari == null) return 0;
                            var hub = ZoneLayout.get().config().hub;
                            player.teleportTo(safari, hub.arrival[0] + 0.5, hub.groundY + hub.arrival[1], hub.arrival[2] + 0.5,
                                    hub.arrivalYaw, 0.0f);
                            return 1;
                        }))
                        .then(Commands.literal("rebuildhub").executes(ctx -> {
                            boolean ok = HubBuilder.build(ctx.getSource().getServer());
                            ctx.getSource().sendSuccess(() -> Component.translatable(ok
                                    ? "cobblesafari.command.hub_rebuilt" : "cobblesafari.command.hub_failed"), true);
                            return ok ? 1 : 0;
                        }))
                        .then(Commands.literal("reload").executes(ctx -> {
                            if (!ConfigManager.reloadGameplay()) {
                                ctx.getSource().sendFailure(Component.translatable("cobblesafari.command.reload_failed"));
                                return 0;
                            }
                            SafariPayment.validate();
                            ctx.getSource().sendSuccess(() -> Component.translatable("cobblesafari.command.reloaded"), true);
                            return 1;
                        }))));
    }

    private static int grant(CommandContext<CommandSourceStack> ctx, int minutes) throws CommandSyntaxException {
        ServerPlayer target = EntityArgument.getPlayer(ctx, "player");
        if (SafariWorld.isSafari(target.level())) {
            return SessionManager.addTime(target, minutes * 60_000L) ? 1 : 0;
        }
        return SessionManager.startSession(target, minutes * 60_000L) ? 1 : 0;
    }

    /** Opens the Safari chapter of the modpack's existing FTB Quests book. */
    private static int openQuests(ServerPlayer player) {
        if (!FabricLoader.getInstance().isModLoaded("ftbquests")) {
            player.displayClientMessage(Component.translatable("cobblesafari.quests.no_ftb").withStyle(ChatFormatting.RED), false);
            return 0;
        }
        String chapter = ConfigManager.config().questChapterId;
        player.server.getCommands().performPrefixedCommand(player.createCommandSourceStack(), "ftbquests open_book " + chapter);
        return 1;
    }
}
