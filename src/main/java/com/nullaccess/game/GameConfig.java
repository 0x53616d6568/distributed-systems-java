package com.nullaccess.game;

import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/**
 * Match configuration chosen by the host. Immutable and defensive: the
 * constructor copies collections so a client cannot mutate live state, and it
 * orders them deterministically so the lobby summary is stable across JVMs
 * (a plain {@code Set.copyOf} randomises iteration order).
 */
public record GameConfig(
        int startingHearts,
        int turnSeconds,
        Set<Integer> years,
        Set<Integer> semesters,
        Set<String> modules,
        int difficultyMin,
        int difficultyMax,
        boolean allowRepeats,
        boolean powerUpsEnabled,
        boolean spectateEliminated,
        boolean hostCanSkip,
        boolean solo
) {
    public static final Set<Integer> ALL_YEARS = orderedInts(List.of(1, 2, 3));
    public static final Set<Integer> ALL_SEMESTERS = orderedInts(List.of(1, 2));
    public static final Set<Integer> VALID_TURN_SECONDS = Set.of(10, 15, 20, 30, 45);

    public GameConfig {
        years = years == null || years.isEmpty() ? ALL_YEARS : orderedInts(years);
        semesters = semesters == null || semesters.isEmpty() ? ALL_SEMESTERS : orderedInts(semesters);
        modules = modules == null ? Set.of() : orderedStrings(modules);
    }

    public static GameConfig defaults() {
        return new GameConfig(3, 20, ALL_YEARS, ALL_SEMESTERS, Set.of(), 1, 4,
                false, true, true, true, false);
    }

    public GameConfig withDefaults() {
        if (startingHearts == 0 && turnSeconds == 0 && years == null) return defaults();
        return this;
    }

    private static Set<Integer> orderedInts(Iterable<Integer> values) {
        TreeSet<Integer> sorted = new TreeSet<>();
        for (Integer value : values) {
            if (value != null) sorted.add(value);
        }
        return Collections.unmodifiableSet(new LinkedHashSet<>(sorted));
    }

    private static Set<String> orderedStrings(Iterable<String> values) {
        TreeSet<String> sorted = new TreeSet<>();
        for (String value : values) {
            if (value != null && !value.isBlank()) sorted.add(value);
        }
        return Collections.unmodifiableSet(new LinkedHashSet<>(sorted));
    }
}
