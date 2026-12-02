package com.nullaccess.game;

import com.nullaccess.question.CurriculumModule;
import com.nullaccess.question.QuestionRepository;
import com.nullaccess.web.GameException;

import java.util.Set;

public final class GameConfigValidator {

    private GameConfigValidator() {
    }

    public static void validate(GameConfig config, QuestionRepository repository) {
        if (config == null) throw GameException.badRequest("INVALID_CONFIG", "Missing configuration.");
        if (config.startingHearts() < 1 || config.startingHearts() > 5) {
            throw GameException.badRequest("INVALID_CONFIG", "Starting hearts must be between 1 and 5.");
        }
        if (!GameConfig.VALID_TURN_SECONDS.contains(config.turnSeconds())) {
            throw GameException.badRequest("INVALID_CONFIG", "Turn duration must be 10, 15, 20, 30 or 45 seconds.");
        }
        if (config.years().isEmpty()) {
            throw GameException.badRequest("INVALID_CONFIG", "Select at least one academic year.");
        }
        for (Integer year : config.years()) {
            if (year == null || year < 1 || year > 3) {
                throw GameException.badRequest("INVALID_CONFIG", "Academic years must be 1, 2 or 3.");
            }
        }
        if (config.semesters().isEmpty()) {
            throw GameException.badRequest("INVALID_CONFIG", "Select at least one semester.");
        }
        for (Integer semester : config.semesters()) {
            if (semester == null || semester < 1 || semester > 2) {
                throw GameException.badRequest("INVALID_CONFIG", "Semesters must be 1 or 2.");
            }
        }
        Set<String> knownModules = repository.curriculum().modules().stream()
                .map(CurriculumModule::id).collect(java.util.stream.Collectors.toSet());
        for (String module : config.modules()) {
            if (!knownModules.contains(module)) {
                throw GameException.badRequest("INVALID_CONFIG", "Unknown module: " + module);
            }
        }
        if (config.difficultyMin() < 1 || config.difficultyMax() > 4
                || config.difficultyMin() > config.difficultyMax()) {
            throw GameException.badRequest("INVALID_CONFIG", "Difficulty range must be within 1..4.");
        }
    }
}
