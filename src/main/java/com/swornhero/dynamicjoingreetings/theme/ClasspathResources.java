package com.swornhero.dynamicjoingreetings.theme;

import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

public final class ClasspathResources {
    private ClasspathResources() {
    }

    public static InputStream open(String path) {
        String normalized = path.startsWith("/") ? path : "/" + path;
        return ClasspathResources.class.getResourceAsStream(normalized);
    }

    public static String readUtf8(String path) throws IOException {
        try (InputStream stream = open(path)) {
            if (stream == null) {
                throw new IOException("Missing classpath resource: " + path);
            }

            return new String(stream.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    public static byte[] readBytes(String path) throws IOException {
        try (InputStream stream = open(path)) {
            if (stream == null) {
                throw new IOException("Missing classpath resource: " + path);
            }

            return stream.readAllBytes();
        }
    }

    public static boolean exists(String path) {
        try (InputStream stream = open(path)) {
            return stream != null;
        } catch (IOException ignored) {
            return false;
        }
    }
}
