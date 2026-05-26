package com.haunc0716.fithire.enums;

import java.util.Arrays;
import java.util.Locale;
import java.util.Optional;

public enum SubscriptionTier {
    FREE("FREE", 0),
    PLUS("PLUS", 1),
    PRO("PRO", 2);

    private final String code;
    private final int level;

    SubscriptionTier(String code, int level) {
        this.code = code;
        this.level = level;
    }

    public String code() {
        return code;
    }

    public int level() {
        return level;
    }

    public static Optional<SubscriptionTier> fromCode(String rawCode) {
        if (rawCode == null || rawCode.isBlank()) {
            return Optional.empty();
        }
        String normalized = rawCode.trim().toUpperCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(item -> item.code.equals(normalized))
                .findFirst();
    }
}
