package com.swornhero.dynamicjoingreetings.theme;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.attribute.BasicFileAttributes;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

public final class ThemeLoader {
    private ThemeLoader() {
    }

    public static ThemeLoadResult load(
            Path themeRoot,
            boolean isolateErrors
    ) throws IOException {
        List<Diagnostic> diagnostics = new ArrayList<>();
        List<ThemeDefinition> loaded = new ArrayList<>();
        Map<String, List<ThemeDefinition>> grouped = new LinkedHashMap<>();

        if (Files.notExists(themeRoot)) {
            return new ThemeLoadResult(
                    List.of(),
                    Map.of(),
                    diagnostics,
                    0,
                    0
            );
        }

        Path normalizedRoot = themeRoot.toAbsolutePath().normalize();
        List<Path> files = new ArrayList<>();

        Files.walkFileTree(normalizedRoot, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult preVisitDirectory(
                    Path dir,
                    BasicFileAttributes attrs
            ) throws IOException {
                if (Files.isSymbolicLink(dir) && !dir.equals(normalizedRoot)) {
                    diagnostics.add(new Diagnostic(
                            relative(normalizedRoot, dir),
                            "",
                            "Skipping symbolic link directory."
                    ));
                    return FileVisitResult.SKIP_SUBTREE;
                }
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult visitFile(
                    Path file,
                    BasicFileAttributes attrs
            ) {
                Path normalized = file.toAbsolutePath().normalize();
                if (!normalized.startsWith(normalizedRoot)) {
                    diagnostics.add(new Diagnostic(
                            file.toString(),
                            "",
                            "Skipping path outside the theme root."
                    ));
                    return FileVisitResult.CONTINUE;
                }

                if (Files.isSymbolicLink(file) || attrs.isSymbolicLink()) {
                    diagnostics.add(new Diagnostic(
                            relative(normalizedRoot, file),
                            "",
                            "Skipping symbolic link."
                    ));
                    return FileVisitResult.CONTINUE;
                }

                if (!attrs.isRegularFile()) {
                    return FileVisitResult.CONTINUE;
                }

                String name = file.getFileName().toString();
                if (!isThemeJson(name)) {
                    return FileVisitResult.CONTINUE;
                }

                files.add(normalized);
                return FileVisitResult.CONTINUE;
            }
        });

        files.sort(Comparator.comparing(path -> relative(normalizedRoot, path)));

        int errorCount = 0;
        for (Path file : files) {
            String label = relative(normalizedRoot, file);
            try {
                String json = Files.readString(file, StandardCharsets.UTF_8);
                ThemeDefinition theme = ThemeValidator.validate(json, label, file);
                loaded.add(theme);
                grouped.computeIfAbsent(theme.id, ignored -> new ArrayList<>())
                        .add(theme);
                if (theme.bothPoolsUnavailable()) {
                    diagnostics.add(new Diagnostic(
                            label,
                            theme.id,
                            "Theme has no available firstJoin or returningJoin pool."
                    ));
                }
            } catch (Exception exception) {
                errorCount++;
                diagnostics.add(new Diagnostic(
                        label,
                        "",
                        exception.getMessage()
                ));
                if (!isolateErrors) {
                    throw new IllegalArgumentException(
                            "Invalid theme file " + label + ": "
                                    + exception.getMessage(),
                            exception
                    );
                }
            }
        }

        Map<String, ThemeDefinition> byId = new LinkedHashMap<>();
        List<ThemeDefinition> accepted = new ArrayList<>();
        int disabledCount = 0;

        for (Map.Entry<String, List<ThemeDefinition>> entry : grouped.entrySet()) {
            List<ThemeDefinition> matches = entry.getValue();
            if (matches.size() > 1) {
                errorCount++;
                for (ThemeDefinition duplicate : matches) {
                    diagnostics.add(new Diagnostic(
                            duplicate.sourceLabel,
                            duplicate.id,
                            "Duplicate theme ID '" + duplicate.id
                                    + "' is quarantined from selection."
                    ));
                }
                if (!isolateErrors) {
                    throw new IllegalArgumentException(
                            "Duplicate theme ID: " + entry.getKey()
                    );
                }
                continue;
            }

            ThemeDefinition theme = matches.getFirst();
            byId.put(theme.id, theme);
            accepted.add(theme);
            if (!theme.enabled) {
                disabledCount++;
            }
        }

        accepted.sort(Comparator.comparing(theme -> theme.id));
        return new ThemeLoadResult(
                accepted,
                byId,
                diagnostics,
                disabledCount,
                errorCount
        );
    }

    public static boolean isThemeJson(String fileName) {
        String lower = fileName.toLowerCase(Locale.ROOT);
        if (!lower.endsWith(".json")) {
            return false;
        }

        return !lower.endsWith(".bak")
                && !lower.endsWith(".tmp")
                && !lower.contains(".bak.")
                && !lower.endsWith(".tmp.json")
                && !lower.startsWith(".");
    }

    private static String relative(Path root, Path file) {
        return root.relativize(file).toString().replace('\\', '/');
    }
}
