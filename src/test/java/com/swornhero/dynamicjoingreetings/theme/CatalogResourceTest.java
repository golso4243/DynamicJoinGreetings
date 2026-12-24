package com.swornhero.dynamicjoingreetings.theme;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.swornhero.dynamicjoingreetings.config.DynamicJoinGreetingsConfig;
import com.swornhero.dynamicjoingreetings.support.TestSupport;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.jar.JarFile;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CatalogResourceTest {
    private static final Pattern PLACEHOLDER = Pattern.compile("\\{([a-z0-9_]+)\\}");
    private static final Set<String> SUPPORTED = Set.of(
            "player",
            "server",
            "theme",
            "season",
            "year",
            "month",
            "day",
            "date",
            "next_theme",
            "days_until_next_theme"
    );

    @Test
    void bundledCatalogMatchesSuppliedPackAndCounts() throws Exception {
        Path root = TestSupport.projectRoot();
        Path pack = root.resolve("DJG-v2/content");
        Path resources = root.resolve("src/main/resources");
        boolean packPresent = Files.isDirectory(pack);

        assertEquals(
                TestSupport.parse(TestSupport.read(resources.resolve("theme-index.json"))),
                TestSupport.parse(ClasspathResources.readUtf8("theme-index.json"))
        );
        assertEquals(
                TestSupport.parse(TestSupport.read(resources.resolve("default-dynamic-join-greetings.json"))),
                TestSupport.parse(ClasspathResources.readUtf8("default-dynamic-join-greetings.json"))
        );
        if (packPresent) {
            assertEquals(
                    TestSupport.parse(TestSupport.read(pack.resolve("theme-index.json"))),
                    TestSupport.parse(ClasspathResources.readUtf8("theme-index.json"))
            );
            assertEquals(
                    TestSupport.parse(TestSupport.read(pack.resolve("default-dynamic-join-greetings.json"))),
                    TestSupport.parse(ClasspathResources.readUtf8("default-dynamic-join-greetings.json"))
            );
        }

        List<String> index = ThemeIndex.load();
        assertEquals(16, index.size());

        int first = 0;
        int returning = 0;
        Set<String> ids = new HashSet<>();
        Set<String> greetings = new HashSet<>();

        DynamicJoinGreetingsConfig config =
                DynamicJoinGreetingsConfig.createDefault();
        first += config.firstJoin.messages.size();
        returning += config.returningJoin.messages.size();
        collect(config.firstJoin.messages, ids, greetings);
        collect(config.returningJoin.messages, ids, greetings);

        for (String relative : index) {
            assertEquals(
                    TestSupport.parse(TestSupport.read(resources.resolve(relative))),
                    TestSupport.parse(ClasspathResources.readUtf8(relative))
            );
            if (packPresent) {
                assertEquals(
                        TestSupport.parse(TestSupport.read(pack.resolve(relative))),
                        TestSupport.parse(ClasspathResources.readUtf8(relative))
                );
            }

            JsonObject theme = TestSupport.parse(
                    ClasspathResources.readUtf8(relative)
            ).getAsJsonObject();
            JsonArray firstMessages = theme.getAsJsonObject("firstJoin")
                    .getAsJsonArray("messages");
            JsonArray returningMessages = theme.getAsJsonObject("returningJoin")
                    .getAsJsonArray("messages");
            first += firstMessages.size();
            returning += returningMessages.size();
            collectJson(firstMessages, ids, greetings);
            collectJson(returningMessages, ids, greetings);
            assertWeightsAndTags(firstMessages);
            assertWeightsAndTags(returningMessages);
        }

        assertEquals(90, first);
        assertEquals(400, returning);
        assertEquals(490, ids.size());
        assertEquals(490, greetings.size());
    }

    @Test
    void productionJarContainsCatalogResources() throws Exception {
        Path libs = TestSupport.projectRoot().resolve("build/libs");
        assertTrue(Files.isDirectory(libs), "build/libs must exist after jar");

        Path jarPath;
        try (Stream<Path> files = Files.list(libs)) {
            jarPath = files
                    .filter(path -> path.getFileName().toString().endsWith(".jar"))
                    .filter(path -> !path.getFileName().toString().contains("sources"))
                    .findFirst()
                    .orElseThrow();
        }

        try (JarFile jar = new JarFile(jarPath.toFile())) {
            assertTrue(jar.getEntry("theme-index.json") != null);
            assertTrue(jar.getEntry("default-dynamic-join-greetings.json") != null);
            for (String relative : ThemeIndex.load()) {
                assertTrue(
                        jar.getEntry(relative) != null,
                        "JAR missing " + relative
                );
            }
            assertTrue(jar.getEntry("DJG-v2/GROK_PROMPT.md") == null);
            assertTrue(jar.getEntry("GROK_PROMPT.md") == null);
        }
    }

    private static void collect(
            List<DynamicJoinGreetingsConfig.MessageEntry> messages,
            Set<String> ids,
            Set<String> greetings
    ) {
        for (DynamicJoinGreetingsConfig.MessageEntry message : messages) {
            assertTrue(ids.add(message.id), "Duplicate ID " + message.id);
            assertTrue(
                    greetings.add(TestSupport.normalizeGreeting(message)),
                    "Duplicate greeting text for " + message.id
            );
            assertPlaceholders(message.lines);
        }
    }

    private static void collectJson(
            JsonArray messages,
            Set<String> ids,
            Set<String> greetings
    ) {
        for (JsonElement element : messages) {
            JsonObject message = element.getAsJsonObject();
            String id = message.get("id").getAsString();
            assertTrue(ids.add(id), "Duplicate ID " + id);
            List<String> lines = new ArrayList<>();
            for (JsonElement line : message.getAsJsonArray("lines")) {
                lines.add(line.getAsString());
            }
            assertTrue(
                    greetings.add(String.join("\n", lines).trim()),
                    "Duplicate greeting text for " + id
            );
            assertPlaceholders(lines);
        }
    }

    private static void assertWeightsAndTags(JsonArray messages) {
        for (JsonElement element : messages) {
            JsonObject message = element.getAsJsonObject();
            assertTrue(message.get("weight").getAsDouble() > 0);
            for (JsonElement line : message.getAsJsonArray("lines")) {
                String text = line.getAsString();
                assertFalse(text.isBlank());
            }
        }
    }

    private static void assertPlaceholders(List<String> lines) {
        for (String line : lines) {
            Matcher matcher = PLACEHOLDER.matcher(line);
            while (matcher.find()) {
                assertTrue(
                        SUPPORTED.contains(matcher.group(1)),
                        "Unsupported placeholder {" + matcher.group(1) + "}"
                );
            }
        }
    }
}
