package com.swornhero.dynamicjoingreetings.command;

import com.mojang.brigadier.Command;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import com.mojang.brigadier.suggestion.SuggestionProvider;
import com.swornhero.dynamicjoingreetings.config.ConfigManager;
import com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig;
import com.swornhero.dynamicjoingreetings.config.RuntimeSnapshot;
import com.swornhero.dynamicjoingreetings.greeting.GreetingResolver;
import com.swornhero.dynamicjoingreetings.greeting.GreetingRuntime;
import com.swornhero.dynamicjoingreetings.greeting.GreetingSelection;
import com.swornhero.dynamicjoingreetings.greeting.GreetingService;
import com.swornhero.dynamicjoingreetings.greeting.RenderContexts;
import com.swornhero.dynamicjoingreetings.message.MessageRenderer;
import com.swornhero.dynamicjoingreetings.message.MessageSelector;
import com.swornhero.dynamicjoingreetings.message.RenderContext;
import com.swornhero.dynamicjoingreetings.theme.ThemeAdminService;
import com.swornhero.dynamicjoingreetings.theme.ThemeCalendar;
import com.swornhero.dynamicjoingreetings.theme.ThemeDefinition;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public final class JoinGreetingsCommands {
    private static final SuggestionProvider<CommandSourceStack> THEME_IDS =
            (context, builder) -> SharedSuggestionProvider.suggest(
                    ConfigManager.snapshot().themes.stream().map(theme -> theme.id),
                    builder
            );

    private JoinGreetingsCommands() {
    }

    public static void register() {
        CommandRegistrationCallback.EVENT.register(
                (dispatcher, registryAccess, environment) ->
                        dispatcher.register(
                                Commands.literal("joingreetings")
                                        .requires(source ->
                                                source.getPermissionContext()
                                                        .permissionLevel()
                                                        .isEqualOrHigherThan(PermissionLevel.GAMEMASTERS)
                                        )
                                        .then(
                                                Commands.literal("preview")
                                                        .then(
                                                                Commands.literal("first")
                                                                        .executes(context ->
                                                                                preview(context, true)
                                                                        )
                                                        )
                                                        .then(
                                                                Commands.literal("returning")
                                                                        .executes(context ->
                                                                                preview(context, false)
                                                                        )
                                                        )
                                        )
                                        .then(
                                                Commands.literal("reload")
                                                        .executes(JoinGreetingsCommands::reload)
                                        )
                                        .then(
                                                Commands.literal("status")
                                                        .executes(context -> status(context, 1))
                                                        .then(
                                                                Commands.argument(
                                                                                "page",
                                                                                IntegerArgumentType.integer(1)
                                                                        )
                                                                        .executes(context ->
                                                                                status(
                                                                                        context,
                                                                                        IntegerArgumentType.getInteger(
                                                                                                context,
                                                                                                "page"
                                                                                        )
                                                                                )
                                                                        )
                                                        )
                                        )
                                        .then(
                                                Commands.literal("simulate")
                                                        .then(
                                                                Commands.literal("first")
                                                                        .executes(context ->
                                                                                simulate(context, true)
                                                                        )
                                                        )
                                                        .then(
                                                                Commands.literal("returning")
                                                                        .executes(context ->
                                                                                simulate(context, false)
                                                                        )
                                                        )
                                        )
                                        .then(themeTree())
                        )
        );
    }

    private static com.mojang.brigadier.builder.LiteralArgumentBuilder<CommandSourceStack>
    themeTree() {
        return Commands.literal("theme")
                .then(Commands.literal("list")
                        .executes(context -> sendPaged(context, StatusFormatter.themeList(ConfigManager.snapshot()), 1))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                .executes(context -> sendPaged(
                                        context,
                                        StatusFormatter.themeList(ConfigManager.snapshot()),
                                        IntegerArgumentType.getInteger(context, "page")
                                ))))
                .then(Commands.literal("current")
                        .executes(context -> sendPaged(
                                context,
                                StatusFormatter.current(ConfigManager.snapshot()),
                                1
                        )))
                .then(Commands.literal("set")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(THEME_IDS)
                                .executes(context -> mutate(
                                        context,
                                        admin().setManual(StringArgumentType.getString(context, "id"))
                                ))
                                .then(Commands.argument("duration", StringArgumentType.word())
                                        .executes(context -> mutate(
                                                context,
                                                admin().setTemporary(
                                                        StringArgumentType.getString(context, "id"),
                                                        StringArgumentType.getString(context, "duration")
                                                )
                                        )))))
                .then(Commands.literal("auto")
                        .executes(context -> mutate(context, admin().setAuto())))
                .then(Commands.literal("off")
                        .executes(context -> mutate(context, admin().setOff())))
                .then(Commands.literal("enable")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(THEME_IDS)
                                .executes(context -> mutate(
                                        context,
                                        admin().setEnabled(
                                                StringArgumentType.getString(context, "id"),
                                                true
                                        )
                                ))))
                .then(Commands.literal("disable")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(THEME_IDS)
                                .executes(context -> mutate(
                                        context,
                                        admin().setEnabled(
                                                StringArgumentType.getString(context, "id"),
                                                false
                                        )
                                ))))
                .then(Commands.literal("preview")
                        .then(Commands.argument("id", StringArgumentType.word())
                                .suggests(THEME_IDS)
                                .executes(context -> themePreview(
                                        context,
                                        StringArgumentType.getString(context, "id"),
                                        false
                                ))
                                .then(Commands.literal("first")
                                        .executes(context -> themePreview(
                                                context,
                                                StringArgumentType.getString(context, "id"),
                                                true
                                        )))
                                .then(Commands.literal("returning")
                                        .executes(context -> themePreview(
                                                context,
                                                StringArgumentType.getString(context, "id"),
                                                false
                                        )))))
                .then(Commands.literal("calendar")
                        .executes(context -> sendPaged(
                                context,
                                StatusFormatter.calendar(ConfigManager.snapshot()),
                                1
                        ))
                        .then(Commands.argument("page", IntegerArgumentType.integer(1))
                                .executes(context -> sendPaged(
                                        context,
                                        StatusFormatter.calendar(ConfigManager.snapshot()),
                                        IntegerArgumentType.getInteger(context, "page")
                                ))))
                .then(Commands.literal("testdate")
                        .then(Commands.argument("date", StringArgumentType.word())
                                .executes(JoinGreetingsCommands::testDate)));
    }

    private static ThemeAdminService admin() {
        return new ThemeAdminService(
                ConfigManager.engine(),
                Clock.systemUTC()
        );
    }

    private static int reload(
            CommandContext<CommandSourceStack> context
    ) {
        boolean successful = ConfigManager.reload();

        if (!successful) {
            context.getSource().sendFailure(
                    Component.literal(
                            "Dynamic Join Greetings could not reload. "
                                    + "The previous configuration remains active. "
                                    + "Check the server console for details."
                    )
            );

            return 0;
        }

        MessageSelector.clear();
        GreetingRuntime.resolver().nextThemeCalculator().invalidate();

        context.getSource().sendSuccess(
                () -> Component.literal(
                        "Dynamic Join Greetings configuration reloaded."
                ),
                false
        );

        return Command.SINGLE_SUCCESS;
    }

    private static int status(
            CommandContext<CommandSourceStack> context,
            int page
    ) {
        return sendPaged(
                context,
                StatusFormatter.status(ConfigManager.snapshot()),
                page
        );
    }

    private static int simulate(
            CommandContext<CommandSourceStack> context,
            boolean firstTime
    ) throws CommandSyntaxException {
        ServerPlayer player =
                context.getSource().getPlayerOrException();

        boolean scheduled = GreetingService.simulateJoin(
                context.getSource().getServer(),
                player.getUUID(),
                firstTime
        );

        if (!scheduled) {
            player.sendSystemMessage(
                    Component.literal(
                            "That greeting cannot be simulated because "
                                    + "the mod or message pool is disabled."
                    ).withStyle(ChatFormatting.RED)
            );

            return 0;
        }

        DynamicJoinGreetingsConfig config = ConfigManager.get();

        player.sendSystemMessage(
                Component.literal(
                        "Scheduled "
                                + (firstTime ? "first-time" : "returning")
                                + " greeting simulation in "
                                + config.delayTicks
                                + " ticks."
                ).withStyle(ChatFormatting.GREEN)
        );

        return Command.SINGLE_SUCCESS;
    }

    private static int preview(
            CommandContext<CommandSourceStack> context,
            boolean firstTime
    ) throws CommandSyntaxException {
        ServerPlayer player =
                context.getSource().getPlayerOrException();

        RuntimeSnapshot snapshot = ConfigManager.snapshot();
        GreetingResolver resolver = GreetingRuntime.resolver();
        Instant instant = resolver.clock().instant();
        GreetingSelection selection = resolver.select(
                snapshot,
                firstTime,
                player.getUUID(),
                "preview",
                false,
                instant
        );

        if (selection.suppressed || selection.messages.isEmpty()) {
            player.sendSystemMessage(
                    Component.literal(
                            selection.reason == null
                                    ? "No message could be selected."
                                    : selection.reason
                    ).withStyle(ChatFormatting.RED)
            );
            return 0;
        }

        sendPrivateSelection(player, snapshot, selection, instant);
        return Command.SINGLE_SUCCESS;
    }

    private static int themePreview(
            CommandContext<CommandSourceStack> context,
            String themeId,
            boolean firstTime
    ) throws CommandSyntaxException {
        ServerPlayer player = context.getSource().getPlayerOrException();
        RuntimeSnapshot snapshot = ConfigManager.snapshot();
        ThemeDefinition theme = snapshot.theme(themeId);
        if (theme == null) {
            player.sendSystemMessage(
                    Component.literal("Unknown theme ID: " + themeId)
                            .withStyle(ChatFormatting.RED)
            );
            return 0;
        }

        if (!theme.enabled) {
            player.sendSystemMessage(
                    Component.literal(
                            "Warning: theme " + themeId + " is disabled."
                    ).withStyle(ChatFormatting.YELLOW)
            );
        }

        GreetingResolver resolver = GreetingRuntime.resolver();
        Instant instant = resolver.clock().instant();
        GreetingSelection selection = resolver.previewTheme(
                snapshot,
                theme,
                firstTime,
                player.getUUID()
        );

        if (selection.suppressed || selection.messages.isEmpty()) {
            player.sendSystemMessage(
                    Component.literal(selection.reason)
                            .withStyle(ChatFormatting.RED)
            );
            return 0;
        }

        sendPrivateSelection(player, snapshot, selection, instant);
        return Command.SINGLE_SUCCESS;
    }

    private static void sendPrivateSelection(
            ServerPlayer player,
            RuntimeSnapshot snapshot,
            GreetingSelection selection,
            Instant instant
    ) {
        RenderContext renderContext = RenderContexts.create(
                snapshot,
                selection.themeResolution,
                GreetingRuntime.resolver().nextChange(snapshot),
                instant,
                player.getName().getString()
        );

        for (DynamicJoinGreetingsConfig.MessageEntry message : selection.messages) {
            for (String line : message.lines) {
                player.sendSystemMessage(MessageRenderer.render(line, renderContext));
            }
        }
    }

    private static int testDate(CommandContext<CommandSourceStack> context) {
        String raw = StringArgumentType.getString(context, "date");
        try {
            LocalDate date = ThemeCalendar.parseIsoDate(raw, "date");
            return sendPaged(
                    context,
                    StatusFormatter.testDate(ConfigManager.snapshot(), date),
                    1
            );
        } catch (RuntimeException exception) {
            context.getSource().sendFailure(
                    Component.literal(
                            "Date must be a strict yyyy-MM-dd value."
                    )
            );
            return 0;
        }
    }

    private static int mutate(
            CommandContext<CommandSourceStack> context,
            ThemeAdminService.MutationResult result
    ) {
        if (!result.success()) {
            context.getSource().sendFailure(Component.literal(result.message()));
            return 0;
        }

        GreetingRuntime.resolver().nextThemeCalculator().invalidate();
        context.getSource().sendSuccess(
                () -> Component.literal(result.message()),
                false
        );
        return Command.SINGLE_SUCCESS;
    }

    private static int sendPaged(
            CommandContext<CommandSourceStack> context,
            List<String> lines,
            int page
    ) {
        for (String line : StatusFormatter.page(lines, page)) {
            context.getSource().sendSuccess(
                    () -> Component.literal(line),
                    false
            );
        }
        return Command.SINGLE_SUCCESS;
    }
}
