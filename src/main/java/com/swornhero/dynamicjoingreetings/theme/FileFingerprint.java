package com.swornhero.dynamicjoingreetings.theme;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.attribute.FileTime;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.Objects;

public final class FileFingerprint {
    public final boolean exists;
    public final long size;
    public final FileTime lastModified;
    public final String sha256;

    private FileFingerprint(
            boolean exists,
            long size,
            FileTime lastModified,
            String sha256
    ) {
        this.exists = exists;
        this.size = size;
        this.lastModified = lastModified;
        this.sha256 = sha256;
    }

    public static FileFingerprint missing() {
        return new FileFingerprint(false, 0L, FileTime.fromMillis(0L), "");
    }

    public static FileFingerprint of(Path path) throws IOException {
        if (!Files.exists(path)) {
            return missing();
        }

        byte[] bytes = Files.readAllBytes(path);
        return new FileFingerprint(
                true,
                bytes.length,
                Files.getLastModifiedTime(path),
                sha256(bytes)
        );
    }

    public boolean matches(FileFingerprint other) {
        if (other == null) {
            return false;
        }

        return exists == other.exists
                && size == other.size
                && Objects.equals(sha256, other.sha256);
    }

    private static String sha256(byte[] bytes) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(bytes));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is required", exception);
        }
    }
}
