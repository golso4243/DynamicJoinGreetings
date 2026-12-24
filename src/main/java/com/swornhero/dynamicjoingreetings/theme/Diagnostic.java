package com.swornhero.dynamicjoingreetings.theme;

public record Diagnostic(
        String file,
        String field,
        String message
) {
    public String formatted() {
        if (field == null || field.isBlank()) {
            return file + ": " + message;
        }

        return file + " (" + field + "): " + message;
    }
}
