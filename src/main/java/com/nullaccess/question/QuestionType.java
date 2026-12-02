package com.nullaccess.question;

import com.fasterxml.jackson.annotation.JsonCreator;

public enum QuestionType {
    MULTIPLE_CHOICE,
    TRUE_FALSE,
    NUMERIC;

    @JsonCreator
    public static QuestionType from(String raw) {
        if (raw == null || raw.isBlank()) return MULTIPLE_CHOICE;
        String normalized = raw.trim().toUpperCase().replace('-', '_').replace(' ', '_');
        return switch (normalized) {
            case "MC", "MULTIPLE_CHOICE", "MULTIPLE-CHOICE" -> MULTIPLE_CHOICE;
            case "TF", "TRUE_FALSE", "TRUE/FALSE", "BOOLEAN" -> TRUE_FALSE;
            case "NUMERIC", "NUMBER", "CALCULATION" -> NUMERIC;
            default -> throw new IllegalArgumentException("Unknown question type: " + raw);
        };
    }
}
