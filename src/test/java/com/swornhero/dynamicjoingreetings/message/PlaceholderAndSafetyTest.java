package com.swornhero.dynamicjoingreetings.message;

import com.swornhero.dynamicjoingreetings.greeting.GreetingService;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PlaceholderAndSafetyTest {
    @Test
    void replacesNewPlaceholdersInOnePassWithoutRecursion() {
        RenderContext context = new RenderContext(
                "{server}",
                "StoneHaven",
                "Christmas Day",
                "Winter",
                "2026",
                "December",
                "Thursday",
                "December 24, 2026",
                "None",
                ""
        );

        String prepared = MessageRenderer.prepareTemplate(
                "{player} on {date} / {theme} / {season} / {next_theme} / {days_until_next_theme} / {unknown}",
                context
        );

        assertEquals(
                "{server} on December 24, 2026 / Christmas Day / Winter / None /  / {unknown}",
                prepared
        );
        assertFalse(prepared.contains("StoneHaven"));
    }

    @Test
    void escapedThemeValuesCannotInjectFormatting() {
        RenderContext context = new RenderContext(
                "Alex",
                "Server",
                "<red>Hacked</red>",
                "Winter",
                "2026",
                "December",
                "Thursday",
                "December 24, 2026",
                "None",
                ""
        );

        Component rendered = MessageRenderer.render(
                "Theme: {theme}",
                context
        );
        assertEquals("Theme: <red>Hacked</red>", rendered.getString());
        assertTrue(
                rendered.getSiblings().stream()
                        .noneMatch(component -> component.getStyle().getColor() != null)
                        && rendered.getStyle().getColor() == null
        );
    }

    @Test
    void greetingServiceClassRemainsLoadable() {
        assertEquals(
                "com.swornhero.dynamicjoingreetings.greeting.GreetingService",
                GreetingService.class.getName()
        );
    }
}
