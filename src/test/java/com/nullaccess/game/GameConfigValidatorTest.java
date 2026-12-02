package com.nullaccess.game;

import com.nullaccess.support.FakeQuestionRepository;
import com.nullaccess.web.GameException;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GameConfigValidatorTest {

    private final FakeQuestionRepository repository = FakeQuestionRepository.standard();

    private static GameConfig config(int hearts, int seconds, Set<Integer> years, Set<Integer> semesters,
                                     Set<String> modules, int min, int max) {
        return new GameConfig(hearts, seconds, years, semesters, modules, min, max,
                false, true, true, true, false);
    }

    @Test
    void acceptsAValidConfiguration() {
        assertThatCode(() -> GameConfigValidator.validate(
                GameConfig.defaults(), repository)).doesNotThrowAnyException();
    }

    @Test
    void acceptsASoloConfiguration() {
        assertThatCode(() -> GameConfigValidator.validate(
                new GameConfig(2, 20, Set.of(1, 2, 3), Set.of(1, 2), Set.of(),
                        1, 4, false, true, true, true, true), repository))
                .doesNotThrowAnyException();
    }

    @Test
    void rejectsHeartsOutsideOneToFive() {
        assertThatThrownBy(() -> GameConfigValidator.validate(config(0, 20, Set.of(1), Set.of(1), Set.of(), 1, 4), repository))
                .isInstanceOf(GameException.class)
                .hasMessageContaining("hearts");
        assertThatThrownBy(() -> GameConfigValidator.validate(config(6, 20, Set.of(1), Set.of(1), Set.of(), 1, 4), repository))
                .isInstanceOf(GameException.class)
                .hasMessageContaining("hearts");
    }

    @Test
    void rejectsUnknownTurnClock() {
        assertThatThrownBy(() -> GameConfigValidator.validate(config(3, 12, Set.of(1), Set.of(1), Set.of(), 1, 4), repository))
                .isInstanceOf(GameException.class)
                .hasMessageContaining("Turn duration");
    }

    @Test
    void rejectsUnknownAcademicYear() {
        assertThatThrownBy(() -> GameConfigValidator.validate(config(3, 20, Set.of(4), Set.of(1), Set.of(), 1, 4), repository))
                .isInstanceOf(GameException.class)
                .hasMessageContaining("Academic years");
    }

    @Test
    void rejectsUnknownSemester() {
        assertThatThrownBy(() -> GameConfigValidator.validate(config(3, 20, Set.of(1), Set.of(3), Set.of(), 1, 4), repository))
                .isInstanceOf(GameException.class)
                .hasMessageContaining("Semesters");
    }

    @Test
    void rejectsUnknownModule() {
        assertThatThrownBy(() -> GameConfigValidator.validate(
                config(3, 20, Set.of(1), Set.of(1), Set.of("NOPE999"), 1, 4), repository))
                .isInstanceOf(GameException.class)
                .hasMessageContaining("Unknown module");
    }

    @Test
    void rejectsDifficultyOutsideOneToFour() {
        assertThatThrownBy(() -> GameConfigValidator.validate(config(3, 20, Set.of(1), Set.of(1), Set.of(), 0, 4), repository))
                .isInstanceOf(GameException.class)
                .hasMessageContaining("Difficulty");
        assertThatThrownBy(() -> GameConfigValidator.validate(config(3, 20, Set.of(1), Set.of(1), Set.of(), 1, 5), repository))
                .isInstanceOf(GameException.class)
                .hasMessageContaining("Difficulty");
        assertThatThrownBy(() -> GameConfigValidator.validate(config(3, 20, Set.of(1), Set.of(1), Set.of(), 3, 2), repository))
                .isInstanceOf(GameException.class)
                .hasMessageContaining("Difficulty");
    }
}
