package com.nullaccess.question;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record Question(
        String id,
        int academicYear,
        int semester,
        String moduleId,
        String moduleName,
        String chapter,
        String learningOutcome,
        String category,
        int difficulty,
        QuestionType type,
        String prompt,
        List<String> options,
        Integer correctOption,
        Double correctValue,
        Double tolerance,
        String explanation,
        String sourceReference,
        String reviewStatus,
        int version
) {
    public Question {
        options = options == null ? List.of() : List.copyOf(options);
        type = type == null ? QuestionType.MULTIPLE_CHOICE : type;
    }

    public boolean isReviewed() {
        return "reviewed".equalsIgnoreCase(reviewStatus);
    }

    public String correctAnswerText() {
        if (type == QuestionType.NUMERIC) {
            return correctValue == null ? "" : String.valueOf(correctValue);
        }
        if (correctOption == null || correctOption < 0 || correctOption >= options.size()) return "";
        return options.get(correctOption);
    }
}
