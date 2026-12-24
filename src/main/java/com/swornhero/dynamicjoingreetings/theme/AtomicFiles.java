package com.swornhero.dynamicjoingreetings.theme;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class AtomicFiles {
    private AtomicFiles() {
    }

    public static void writeUtf8(Path target, String contents) throws IOException {
        writeBytes(target, contents.getBytes(StandardCharsets.UTF_8));
    }

    public static void writeBytes(Path target, byte[] contents) throws IOException {
        Path parent = target.getParent();
        if (parent != null) {
            Files.createDirectories(parent);
        }

        Path temporaryPath = target.resolveSibling(
                target.getFileName() + ".tmp"
        );

        Files.write(temporaryPath, contents);

        try {
            Files.move(
                    temporaryPath,
                    target,
                    StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE
            );
        } catch (AtomicMoveNotSupportedException exception) {
            Files.move(
                    temporaryPath,
                    target,
                    StandardCopyOption.REPLACE_EXISTING
            );
        }
    }

    public static void backupWithoutOverwrite(Path source, Path backup)
            throws IOException {
        if (Files.exists(backup)) {
            return;
        }

        Files.copy(source, backup);
    }
}
