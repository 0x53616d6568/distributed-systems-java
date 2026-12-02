package com.nullaccess.question;

import java.util.Set;

public record QuestionFilter(
        Set<Integer> years,
        Set<Integer> semesters,
        Set<String> modules,
        int difficultyMin,
        int difficultyMax
) {
    public boolean matches(Question q) {
        if (!years.isEmpty() && !years.contains(q.academicYear())) return false;
        if (!semesters.isEmpty() && !semesters.contains(q.semester())) return false;
        if (!modules.isEmpty() && !modules.contains(q.moduleId())) return false;
        return q.difficulty() >= difficultyMin && q.difficulty() <= difficultyMax;
    }
}
