package com.swornhero.dynamicjoingreetings.greeting;

import com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig;
import com.swornhero.dynamicjoingreetings.config.RuntimeSnapshot;
import com.swornhero.dynamicjoingreetings.message.MessageSelector;
import com.swornhero.dynamicjoingreetings.theme.MessageMode;
import com.swornhero.dynamicjoingreetings.theme.NextThemeCalculator;
import com.swornhero.dynamicjoingreetings.theme.NextThemeChange;
import com.swornhero.dynamicjoingreetings.theme.ThemeDefinition;
import com.swornhero.dynamicjoingreetings.theme.ThemePool;
import com.swornhero.dynamicjoingreetings.theme.ThemeResolution;
import com.swornhero.dynamicjoingreetings.theme.ThemeResolver;

import java.time.Clock;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

public final class GreetingResolver {
    private final Clock clock;
    private final Random random;
    private final NextThemeCalculator nextThemeCalculator;

    public GreetingResolver(
            Clock clock,
            Random random,
            NextThemeCalculator nextThemeCalculator
    ) {
        this.clock = clock;
        this.random = random;
        this.nextThemeCalculator = nextThemeCalculator;
    }

    public Clock clock() {
        return clock;
    }

    public NextThemeCalculator nextThemeCalculator() {
        return nextThemeCalculator;
    }

    public ThemeResolution resolveTheme(RuntimeSnapshot snapshot) {
        return resolveTheme(snapshot, clock.instant());
    }

    public ThemeResolution resolveTheme(RuntimeSnapshot snapshot, Instant instant) {
        return ThemeResolver.resolve(
                instant,
                snapshot.themeSettings,
                snapshot.themesById,
                snapshot.override
        );
    }

    public NextThemeChange nextChange(RuntimeSnapshot snapshot) {
        return nextThemeCalculator.nextChange(
                clock.instant(),
                snapshot.themeSettings,
                snapshot.themesById,
                snapshot.override,
                snapshot.identity
        );
    }

    public GreetingSelection select(
            RuntimeSnapshot snapshot,
            boolean firstJoin,
            UUID playerId,
            String channel,
            boolean consume
    ) {
        return select(snapshot, firstJoin, playerId, channel, consume, clock.instant());
    }

    public GreetingSelection select(
            RuntimeSnapshot snapshot,
            boolean firstJoin,
            UUID playerId,
            String channel,
            boolean consume,
            Instant instant
    ) {
        DynamicJoinGreetingsConfig config = snapshot.config;
        ThemeResolution resolution = resolveTheme(snapshot, instant);

        if (!snapshot.greetingsActive || !config.enabled) {
            return GreetingSelection.suppressed(
                    resolution,
                    snapshot.inactiveReason == null
                            ? "Greetings are disabled."
                            : snapshot.inactiveReason
            );
        }

        DynamicJoinGreetingsConfig.MessagePool basePool = firstJoin
                ? config.firstJoin
                : config.returningJoin;

        if (!basePool.enabled || basePool.messages.isEmpty()) {
            return GreetingSelection.suppressed(
                    resolution,
                    "The base message pool is disabled or empty."
            );
        }

        String poolSuffix = firstJoin ? "firstJoin" : "returningJoin";
        ThemeDefinition theme = resolution.theme;

        if (theme == null
                && snapshot.themeSettings.mode
                == com.swornhero.dynamicjoingreetings.theme.ThemeMode.MANUAL
                && !snapshot.themeSettings.fallbackToDefault
                && (snapshot.override == null || !snapshot.override.activeAt(instant))) {
            return GreetingSelection.suppressed(
                    resolution,
                    resolution.reason
            );
        }
        ThemePool themedPool = theme == null ? null : theme.pool(firstJoin);
        boolean themedAvailable = themedPool != null && themedPool.available();
        MessageMode mode = snapshot.themeSettings.effectiveMessageMode(theme);
        double chance = snapshot.themeSettings.effectiveChance(theme);

        if (theme == null) {
            DynamicJoinGreetingsConfig.MessageEntry base = selectFrom(
                    channel + ":default:" + poolSuffix,
                    basePool,
                    config.selection,
                    playerId,
                    consume
            );
            return result(base, null, basePool.audience, resolution, mode, "Default greetings");
        }

        if (!themedAvailable) {
            if (mode == MessageMode.APPEND) {
                DynamicJoinGreetingsConfig.MessageEntry base = selectFrom(
                        channel + ":default:" + poolSuffix,
                        basePool,
                        config.selection,
                        playerId,
                        consume
                );
                return result(
                        base,
                        null,
                        basePool.audience,
                        resolution,
                        mode,
                        "Themed pool unavailable; APPEND kept the base greeting."
                );
            }

            if (mode == MessageMode.MIX) {
                boolean useTheme = random.nextDouble() < chance;
                if (!useTheme || snapshot.themeSettings.fallbackToDefault) {
                    DynamicJoinGreetingsConfig.MessageEntry base = selectFrom(
                            channel + ":default:" + poolSuffix,
                            basePool,
                            config.selection,
                            playerId,
                            consume
                    );
                    return result(
                            base,
                            null,
                            basePool.audience,
                            resolution,
                            mode,
                            useTheme
                                    ? "Themed pool unavailable; MIX fell back to default."
                                    : "MIX selected the default pool."
                    );
                }

                return GreetingSelection.suppressed(
                        resolution,
                        "Themed pool unavailable and fallbackToDefault is false."
                );
            }

            if (snapshot.themeSettings.fallbackToDefault) {
                DynamicJoinGreetingsConfig.MessageEntry base = selectFrom(
                        channel + ":default:" + poolSuffix,
                        basePool,
                        config.selection,
                        playerId,
                        consume
                );
                return result(
                        base,
                        null,
                        basePool.audience,
                        resolution,
                        mode,
                        "Themed pool unavailable; fell back to default."
                );
            }

            return GreetingSelection.suppressed(
                    resolution,
                    "Themed pool unavailable and fallbackToDefault is false."
            );
        }

        DynamicJoinGreetingsConfig.MessagePool themeMessagePool =
                themedPool.asMessagePool(basePool.audience);

        return switch (mode) {
            case REPLACE -> {
                DynamicJoinGreetingsConfig.MessageEntry themed = selectFrom(
                        channel + ":" + theme.id + ":" + poolSuffix,
                        themeMessagePool,
                        config.selection,
                        playerId,
                        consume
                );
                yield result(
                        themed,
                        null,
                        basePool.audience,
                        resolution,
                        mode,
                        "REPLACE selected a themed greeting."
                );
            }
            case MIX -> {
                boolean useTheme = random.nextDouble() < chance;
                if (useTheme) {
                    DynamicJoinGreetingsConfig.MessageEntry themed = selectFrom(
                            channel + ":" + theme.id + ":" + poolSuffix,
                            themeMessagePool,
                            config.selection,
                            playerId,
                            consume
                    );
                    yield result(
                            themed,
                            null,
                            basePool.audience,
                            resolution,
                            mode,
                            "MIX selected a themed greeting."
                    );
                }

                DynamicJoinGreetingsConfig.MessageEntry base = selectFrom(
                        channel + ":default:" + poolSuffix,
                        basePool,
                        config.selection,
                        playerId,
                        consume
                );
                yield result(
                        base,
                        null,
                        basePool.audience,
                        resolution,
                        mode,
                        "MIX selected a default greeting."
                );
            }
            case APPEND -> {
                DynamicJoinGreetingsConfig.MessageEntry base = selectFrom(
                        channel + ":default:" + poolSuffix,
                        basePool,
                        config.selection,
                        playerId,
                        consume
                );
                DynamicJoinGreetingsConfig.MessageEntry themed = selectFrom(
                        channel + ":" + theme.id + ":" + poolSuffix,
                        themeMessagePool,
                        config.selection,
                        playerId,
                        consume
                );
                yield result(
                        base,
                        themed,
                        basePool.audience,
                        resolution,
                        mode,
                        "APPEND selected base and themed greetings."
                );
            }
        };
    }

    public GreetingSelection previewTheme(
            RuntimeSnapshot snapshot,
            ThemeDefinition theme,
            boolean firstJoin,
            UUID playerId
    ) {
        DynamicJoinGreetingsConfig.MessagePool basePool = firstJoin
                ? snapshot.config.firstJoin
                : snapshot.config.returningJoin;
        ThemePool themedPool = theme.pool(firstJoin);
        ThemeResolution resolution = new ThemeResolution(
                theme,
                "Theme preview",
                snapshot.themeSettings.mode,
                snapshot.themeSettings.mode,
                snapshot.override,
                false,
                null
        );

        if (themedPool == null || !themedPool.available()) {
            return GreetingSelection.suppressed(
                    resolution,
                    "That theme has no available "
                            + (firstJoin ? "firstJoin" : "returningJoin")
                            + " pool."
            );
        }

        DynamicJoinGreetingsConfig.MessageEntry themed = selectFrom(
                "preview:" + theme.id + ":"
                        + (firstJoin ? "firstJoin" : "returningJoin"),
                themedPool.asMessagePool(basePool.audience),
                snapshot.config.selection,
                playerId,
                true
        );

        return result(
                themed,
                null,
                basePool.audience,
                resolution,
                MessageMode.REPLACE,
                "Theme preview"
        );
    }

    private DynamicJoinGreetingsConfig.MessageEntry selectFrom(
            String poolName,
            DynamicJoinGreetingsConfig.MessagePool pool,
            DynamicJoinGreetingsConfig.SelectionSettings settings,
            UUID playerId,
            boolean consume
    ) {
        if (consume) {
            return MessageSelector.select(poolName, pool, settings, playerId);
        }
        return MessageSelector.peek(poolName, pool, settings, playerId);
    }

    private static GreetingSelection result(
            DynamicJoinGreetingsConfig.MessageEntry first,
            DynamicJoinGreetingsConfig.MessageEntry second,
            DynamicJoinGreetingsConfig.Audience audience,
            ThemeResolution resolution,
            MessageMode mode,
            String reason
    ) {
        if (first == null) {
            return GreetingSelection.suppressed(
                    resolution,
                    "No message could be selected."
            );
        }

        List<DynamicJoinGreetingsConfig.MessageEntry> messages = new ArrayList<>();
        messages.add(first);
        if (second != null) {
            messages.add(second);
        }

        return new GreetingSelection(
                messages,
                audience,
                resolution,
                mode,
                false,
                reason
        );
    }
}
