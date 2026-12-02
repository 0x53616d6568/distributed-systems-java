package com.nullaccess.security;

import java.text.Normalizer;
import java.util.regex.Pattern;

public final class PlayerNames {
    private static final Pattern ALLOWED = Pattern.compile("[\\p{L}\\p{N}][\\p{L}\\p{N} ._'\\-]{1,19}");
    private static final Pattern WHITESPACE = Pattern.compile("\\s+");

    private PlayerNames() {
    }

    public static String normalize(String raw) {
        if (raw == null) return "";
        String value = Normalizer.normalize(raw, Normalizer.Form.NFKC);
        value = value.replaceAll("[\\p{Cntrl}\\p{Cf}]", "");
        value = value.replace('<', ' ').replace('>', ' ').replace('&', ' ')
                .replace('"', ' ').replace('\'', ' ').replace('/', ' ')
                .replace('\\', ' ').replace('{', ' ').replace('}', ' ');
        value = WHITESPACE.matcher(value).replaceAll(" ").trim();
        return value;
    }

    public static String validate(String raw) {
        String name = normalize(raw);
        if (name.length() < 2) return "Display name must be at least 2 characters.";
        if (name.length() > 20) return "Display name must be at most 20 characters.";
        if (!ALLOWED.matcher(name).matches()) {
            return "Use letters, numbers, spaces, dots, underscores or hyphens.";
        }
        return null;
    }
}
