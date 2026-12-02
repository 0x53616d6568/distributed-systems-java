package com.nullaccess.question;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Validates the authored bank before the server accepts its first connection.
 * A broken question bank is a deployment error, not a runtime surprise.
 */
public final class QuestionValidator {

    private QuestionValidator() {
    }

    public static List<String> validate(CurriculumIndex index, List<Question> questions) {
        List<String> errors = new ArrayList<>();
        Map<String, CurriculumModule> modules = new java.util.HashMap<>();
        Set<String> moduleIds = new HashSet<>();

        if (index == null || index.modules().isEmpty()) {
            errors.add("curriculum-index.json contains no modules");
            return errors;
        }
        for (CurriculumModule module : index.modules()) {
            if (module.id() == null || module.id().isBlank()) {
                errors.add("curriculum module with blank id");
                continue;
            }
            if (!moduleIds.add(module.id())) {
                errors.add("duplicate curriculum module id: " + module.id());
            }
            if (module.year() < 1 || module.year() > 3) {
                errors.add("module " + module.id() + " has invalid year " + module.year());
            }
            if (module.semester() < 1 || module.semester() > 2) {
                errors.add("module " + module.id() + " has invalid semester " + module.semester());
            }
            if (module.name() == null || module.name().isBlank()) {
                errors.add("module " + module.id() + " has no name");
            }
            modules.put(module.id(), module);
        }

        Set<String> ids = new HashSet<>();
        for (Question q : questions) {
            String where = q.id() == null ? "<missing id>" : q.id();
            if (q.id() == null || q.id().isBlank()) {
                errors.add("question with blank id");
                continue;
            }
            if (!ids.add(q.id())) {
                errors.add("duplicate question id: " + q.id());
            }
            CurriculumModule module = modules.get(q.moduleId());
            if (module == null) {
                errors.add(where + ": unknown moduleId " + q.moduleId());
            } else {
                if (q.academicYear() != module.year()) {
                    errors.add(where + ": academicYear " + q.academicYear() + " != module year " + module.year());
                }
                if (q.semester() != module.semester()) {
                    errors.add(where + ": semester " + q.semester() + " != module semester " + module.semester());
                }
            }
            if (q.difficulty() < 1 || q.difficulty() > 4) {
                errors.add(where + ": difficulty must be 1..4");
            }
            if (q.prompt() == null || q.prompt().isBlank()) {
                errors.add(where + ": blank prompt");
            }
            if (q.explanation() == null || q.explanation().isBlank()) {
                errors.add(where + ": blank explanation");
            }
            if (!q.isReviewed()) {
                errors.add(where + ": reviewStatus must be 'reviewed' for production");
            }
            if (q.version() < 1) {
                errors.add(where + ": version must be >= 1");
            }
            if (q.sourceReference() == null || q.sourceReference().isBlank()) {
                errors.add(where + ": missing sourceReference");
            }
            switch (q.type()) {
                case MULTIPLE_CHOICE -> {
                    if (q.options().size() != 4) {
                        errors.add(where + ": multiple-choice needs exactly 4 options");
                    }
                    if (q.correctOption() == null || q.correctOption() < 0 || q.correctOption() >= q.options().size()) {
                        errors.add(where + ": correctOption out of range");
                    }
                }
                case TRUE_FALSE -> {
                    if (q.options().size() != 2) {
                        errors.add(where + ": true/false needs exactly 2 options");
                    }
                    if (q.correctOption() == null || q.correctOption() < 0 || q.correctOption() > 1) {
                        errors.add(where + ": true/false correctOption must be 0 or 1");
                    }
                }
                case NUMERIC -> {
                    if (q.correctValue() == null) {
                        errors.add(where + ": numeric question needs correctValue");
                    }
                    if (q.tolerance() == null || q.tolerance() < 0) {
                        errors.add(where + ": numeric question needs a non-negative tolerance");
                    }
                }
            }
        }
        return errors;
    }
}
