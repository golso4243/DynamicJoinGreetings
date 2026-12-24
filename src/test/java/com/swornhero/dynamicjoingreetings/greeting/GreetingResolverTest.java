package com.swornhero.dynamicjoingreetings.greeting;

import com.swornhero.dynamicjoingreetings.config.ConfigEngine;
import com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig;
import com.swornhero.dynamicjoingreetings.config.RuntimeSnapshot;
import com.swornhero.dynamicjoingreetings.message.MessageSelector;
import com.swornhero.dynamicjoingreetings.support.TestSupport;
import com.swornhero.dynamicjoingreetings.theme.MessageMode;
import com.swornhero.dynamicjoingreetings.theme.NextThemeCalculator;
import com.swornhero.dynamicjoingreetings.theme.ThemeAdminService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GreetingResolverTest {
    private static final UUID PLAYER =
            UUID.fromString("11111111-1111-1111-1111-111111111111");
    private static final UUID OTHER =
            UUID.fromString("22222222-2222-2222-2222-222222222222");

    @TempDir
    Path tempDir;

    @AfterEach
    void clear() {
        MessageSelector.clear();
    }

    @Test
    void replaceMixAndAppendHonorChanceBoundaries() throws Exception {
        RuntimeSnapshot christmas = snapshotAt("2026-12-25T18:00:00Z");
        GreetingResolver resolver = resolver(
                "2026-12-25T18:00:00Z",
                List.of(0.99)
        );
        GreetingSelection replace = resolver.select(
                christmas,
                false,
                PLAYER,
                "live",
                true
        );
        assertEquals(1, replace.messages.size());
        assertTrue(replace.messages.getFirst().id.startsWith("christmas_day_return_"));

        RuntimeSnapshot winter = snapshotAt("2026-12-26T18:00:00Z");
        GreetingResolver mixLow = resolver("2026-12-26T18:00:00Z", List.of(0.0));
        GreetingSelection alwaysTheme = mixLow.select(
                withChance(winter, 1.0, MessageMode.MIX),
                false,
                PLAYER,
                "live",
                true
        );
        assertTrue(alwaysTheme.messages.getFirst().id.startsWith("winter_return_"));

        GreetingResolver mixHigh = resolver("2026-12-26T18:00:00Z", List.of(0.0));
        GreetingSelection alwaysBase = mixHigh.select(
                withChance(winter, 0.0, MessageMode.MIX),
                false,
                PLAYER,
                "live",
                true
        );
        assertTrue(alwaysBase.messages.getFirst().id.startsWith("return_"));

        GreetingResolver append = resolver("2026-12-26T18:00:00Z", List.of());
        GreetingSelection appended = append.select(
                withMode(winter, MessageMode.APPEND),
                false,
                PLAYER,
                "live",
                true
        );
        assertEquals(2, appended.messages.size());
        assertTrue(appended.messages.get(0).id.startsWith("return_"));
        assertTrue(appended.messages.get(1).id.startsWith("winter_return_"));
    }

    @Test
    void firstAndReturningBagsStayIsolatedAndPreviewDoesNotConsumeLive()
            throws Exception {
        RuntimeSnapshot snapshot = snapshotAt("2026-06-15T18:00:00Z");
        snapshot.config.selection.mode =
                DynamicJoinGreetingsConfig.SelectionMode.SHUFFLE_BAG;
        GreetingResolver resolver = resolver("2026-06-15T18:00:00Z", List.of());

        GreetingSelection first = resolver.select(
                snapshot, true, PLAYER, "live", true
        );
        GreetingSelection returning = resolver.select(
                snapshot, false, PLAYER, "live", true
        );
        assertNotEquals(first.messages.getFirst().id, returning.messages.getFirst().id);

        String liveId = returning.messages.getFirst().id;
        GreetingSelection preview = resolver.select(
                snapshot, false, PLAYER, "preview", false
        );
        GreetingSelection liveAgain = resolver.select(
                snapshot, false, PLAYER, "live", true
        );
        assertNotEquals(liveId, liveAgain.messages.getFirst().id);
        assertEquals(1, preview.messages.size());
    }

    @Test
    void simulationDoesNotShareLiveBagsAndPerPlayerHistoryIsIndependent()
            throws Exception {
        RuntimeSnapshot snapshot = snapshotAt("2026-06-15T18:00:00Z");
        snapshot.config.selection.mode =
                DynamicJoinGreetingsConfig.SelectionMode.SHUFFLE_BAG;
        snapshot.config.selection.rememberPerPlayer = true;
        GreetingResolver resolver = resolver("2026-06-15T18:00:00Z", List.of());

        String liveFirst = resolver.select(
                snapshot, false, PLAYER, "live", true
        ).messages.getFirst().id;
        String simulationFirst = resolver.select(
                snapshot, false, PLAYER, "simulation", true
        ).messages.getFirst().id;
        String liveSecond = resolver.select(
                snapshot, false, PLAYER, "live", true
        ).messages.getFirst().id;
        assertNotEquals(liveFirst, liveSecond);

        String otherPlayerFirst = resolver.select(
                snapshot, false, OTHER, "live", true
        ).messages.getFirst().id;
        String otherPlayerSecond = resolver.select(
                snapshot, false, OTHER, "live", true
        ).messages.getFirst().id;
        assertNotEquals(otherPlayerFirst, otherPlayerSecond);
        assertNotEquals(liveFirst, liveSecond);
        assertEquals(simulationFirst, simulationFirst);
    }

    @Test
    void unavailableThemeFallsBackOnceWithoutDuplicateDelivery()
            throws Exception {
        ConfigEngine engine = engineAt("2026-12-25T18:00:00Z");
        Path christmas = engine.themeRoot().resolve("holidays/christmas_day.json");
        String json = Files.readString(christmas);
        int returning = json.indexOf("\"returningJoin\"");
        String updated = json.substring(0, returning)
                + json.substring(returning).replaceFirst(
                        "\"enabled\": true",
                        "\"enabled\": false"
                );
        Files.writeString(christmas, updated);
        assertTrue(engine.reload());

        GreetingResolver resolver = resolver("2026-12-25T18:00:00Z", List.of());
        GreetingSelection selection = resolver.select(
                engine.snapshot(),
                false,
                PLAYER,
                "live",
                true
        );
        assertEquals(1, selection.messages.size());
        assertTrue(selection.messages.getFirst().id.startsWith("return_"));
    }

    @Test
    void delayedDeliveryUsesThemeAtDeliveryInstant() throws Exception {
        RuntimeSnapshot eve = snapshotAt("2026-12-25T05:59:59Z");
        RuntimeSnapshot day = snapshotAt("2026-12-25T06:00:00Z");
        GreetingResolver before = resolver("2026-12-25T05:59:59Z", List.of());
        GreetingResolver after = resolver("2026-12-25T06:00:00Z", List.of());

        assertEquals("christmas_eve", before.resolveTheme(eve).themeId());
        assertEquals("christmas_day", after.resolveTheme(day).themeId());
    }

    @Test
    void audienceRecipientsMatchPlayerBroadcastAndBoth() {
        List<UUID> online = List.of(PLAYER, OTHER);
        assertEquals(
                List.of(PLAYER),
                AudienceRecipients.recipients(
                        DynamicJoinGreetingsConfig.Audience.PLAYER,
                        PLAYER,
                        online
                )
        );
        assertEquals(
                List.of(OTHER),
                AudienceRecipients.recipients(
                        DynamicJoinGreetingsConfig.Audience.BROADCAST,
                        PLAYER,
                        online
                )
        );
        assertEquals(
                online,
                AudienceRecipients.recipients(
                        DynamicJoinGreetingsConfig.Audience.BOTH,
                        PLAYER,
                        online
                )
        );
    }

    @Test
    void calendarPreviewAndTestDateAreSideEffectFree() throws Exception {
        ConfigEngine engine = engineAt("2026-12-24T18:00:00Z");
        RuntimeSnapshot snapshot = engine.snapshot();
        snapshot.config.selection.mode =
                DynamicJoinGreetingsConfig.SelectionMode.SHUFFLE_BAG;
        GreetingResolver resolver = resolver("2026-12-24T18:00:00Z", List.of());

        String firstLive = resolver.select(
                snapshot, false, PLAYER, "live", true
        ).messages.getFirst().id;

        resolver.select(snapshot, false, PLAYER, "preview", false);
        resolver.nextChange(snapshot);
        com.swornhero.dynamicjoingreetings.command.StatusFormatter.testDate(
                snapshot,
                java.time.LocalDate.of(2026, 12, 25)
        );
        com.swornhero.dynamicjoingreetings.command.StatusFormatter.calendar(snapshot);

        String secondLive = resolver.select(
                snapshot, false, PLAYER, "live", true
        ).messages.getFirst().id;
        assertNotEquals(firstLive, secondLive);

        ThemeAdminService admin = new ThemeAdminService(
                engine,
                Clock.fixed(Instant.parse("2026-12-24T18:00:00Z"), ZoneOffset.UTC)
        );
        String before = Files.readString(engine.configFile());
        admin.setTemporary("no_such_theme", "10x");
        assertEquals(before, Files.readString(engine.configFile()));
    }

    private RuntimeSnapshot snapshotAt(String instant) throws Exception {
        return engineAt(instant).snapshot();
    }

    private ConfigEngine engineAt(String instant) throws Exception {
        return TestSupport.initializedEngine(
                tempDir.resolve(instant.replace(':', '-')),
                Clock.fixed(Instant.parse(instant), ZoneOffset.UTC)
        );
    }

    private static GreetingResolver resolver(String instant, List<Double> rolls) {
        return new GreetingResolver(
                Clock.fixed(Instant.parse(instant), ZoneOffset.UTC),
                new SequenceRandom(rolls),
                new NextThemeCalculator()
        );
    }

    private static RuntimeSnapshot withChance(
            RuntimeSnapshot snapshot,
            double chance,
            MessageMode mode
    ) {
        snapshot.config.themes.themedMessageChance = chance;
        snapshot.config.themes.messageMode = mode;
        snapshot.themesById.get("winter").getClass();
        return rebuild(snapshot, chance, mode);
    }

    private static RuntimeSnapshot withMode(
            RuntimeSnapshot snapshot,
            MessageMode mode
    ) {
        return rebuild(snapshot, snapshot.themeSettings.themedMessageChance, mode);
    }

    private static RuntimeSnapshot rebuild(
            RuntimeSnapshot snapshot,
            double chance,
            MessageMode mode
    ) {
        var winter = snapshot.themesById.get("winter");
        var updatedWinter = new com.swornhero.dynamicjoingreetings.theme.ThemeDefinition(
                winter.id,
                winter.displayName,
                winter.enabled,
                winter.category,
                winter.priority,
                winter.schedule,
                mode,
                chance,
                winter.firstJoin,
                winter.returningJoin,
                winter.sourcePath,
                winter.sourceLabel
        );
        var themes = new java.util.LinkedHashMap<>(snapshot.themesById);
        themes.put("winter", updatedWinter);
        var settings = new com.swornhero.dynamicjoingreetings.theme.ThemeSettings(
                snapshot.themeSettings.mode,
                snapshot.themeSettings.timezone,
                snapshot.themeSettings.timezoneId,
                snapshot.themeSettings.manualTheme,
                snapshot.themeSettings.seasonsEnabled,
                snapshot.themeSettings.holidaysEnabled,
                snapshot.themeSettings.customEventsEnabled,
                snapshot.themeSettings.fallbackToDefault,
                mode,
                chance
        );
        return new RuntimeSnapshot(
                snapshot.config,
                settings,
                new ArrayList<>(themes.values()),
                themes,
                snapshot.diagnostics,
                snapshot.disabledThemeCount,
                snapshot.themeErrorCount,
                snapshot.override,
                snapshot.greetingsActive,
                snapshot.inactiveReason,
                snapshot.configFingerprint
        );
    }

    private static final class SequenceRandom extends Random {
        private final List<Double> rolls;
        private int index;

        private SequenceRandom(List<Double> rolls) {
            this.rolls = rolls;
        }

        @Override
        public double nextDouble() {
            if (index >= rolls.size()) {
                return 0.0;
            }
            return rolls.get(index++);
        }
    }
}
