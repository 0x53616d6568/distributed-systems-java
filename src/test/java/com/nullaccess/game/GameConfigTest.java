package com.nullaccess.game;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GameConfigTest {

    @Test
    void yearsAndSemestersAreOrderedDeterministically() {
        GameConfig config = new GameConfig(3, 20, Set.of(3, 1, 2), Set.of(2, 1), Set.of(),
                1, 4, false, true, true, true, false);

        assertThat(config.years()).containsExactly(1, 2, 3);
        assertThat(config.semesters()).containsExactly(1, 2);
    }

    @Test
    void moduleIdsAreSortedAndDeduplicated() {
        GameConfig config = new GameConfig(3, 20, Set.of(1), Set.of(1),
                new LinkedHashSet<>(List.of("TEL301", "ALG101", "TEL301")),
                1, 4, false, true, true, true, false);

        assertThat(config.modules()).containsExactly("ALG101", "TEL301");
    }

    @Test
    void emptySelectionsFallBackToAll() {
        GameConfig config = new GameConfig(3, 20, Set.of(), Set.of(), Set.of(),
                1, 4, false, true, true, true, false);

        assertThat(config.years()).containsExactly(1, 2, 3);
        assertThat(config.semesters()).containsExactly(1, 2);
        assertThat(config.modules()).isEmpty();
    }

    @Test
    void defaultsMatchTheClientDefaults() {
        GameConfig config = GameConfig.defaults();

        assertThat(config.startingHearts()).isEqualTo(3);
        assertThat(config.turnSeconds()).isEqualTo(20);
        assertThat(config.years()).containsExactly(1, 2, 3);
        assertThat(config.semesters()).containsExactly(1, 2);
        assertThat(config.allowRepeats()).isFalse();
        assertThat(config.powerUpsEnabled()).isTrue();
    }

    @Test
    void collectionsAreImmutable() {
        GameConfig config = GameConfig.defaults();

        assertThatThrownBy(() -> config.years().add(4))
                .isInstanceOf(UnsupportedOperationException.class);
        assertThatThrownBy(() -> config.modules().add("HACK"))
                .isInstanceOf(UnsupportedOperationException.class);
    }

    @Test
    void nullSetsFallBackToAll() {
        GameConfig config = new GameConfig(3, 20, null, null, null,
                1, 4, false, true, true, true, false);

        assertThat(config.years()).containsExactly(1, 2, 3);
        assertThat(config.semesters()).containsExactly(1, 2);
        assertThat(config.modules()).isEmpty();
    }

    @Test
    void soloDefaultsToFalseAndCanBeEnabled() {
        assertThat(GameConfig.defaults().solo()).isFalse();
        assertThat(new GameConfig(3, 20, Set.of(1, 2, 3), Set.of(1, 2), Set.of(),
                1, 4, false, true, true, true, true).solo()).isTrue();
    }
}
