package com.nullaccess.game;

import java.time.Instant;

public record Resolution(
        String playerId,
        String playerName,
        String questionId,
        String questionType,
        java.util.List<String> options,
        Integer correctOption,
        Double correctValue,
        Double tolerance,
        String correctAnswerText,
        Integer submittedOption,
        Double submittedValue,
        boolean correct,
        boolean timedOut,
        boolean skipped,
        int heartDelta,
        int scoreDelta,
        boolean eliminated,
        String explanation,
        String chapter,
        String moduleName,
        String learningOutcome,
        Instant resolvedAt
) {
}
