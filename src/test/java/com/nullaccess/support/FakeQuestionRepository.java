package com.nullaccess.support;

import com.nullaccess.question.CurriculumIndex;
import com.nullaccess.question.CurriculumModule;
import com.nullaccess.question.Question;
import com.nullaccess.question.QuestionFilter;
import com.nullaccess.question.QuestionRepository;
import com.nullaccess.question.QuestionType;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * A tiny, fully controlled question bank. Every module carries one question
 * shape so a test can force multiple-choice, true/false or numeric turns by
 * filtering on a single module.
 */
public final class FakeQuestionRepository implements QuestionRepository {

    private final CurriculumIndex curriculum;
    private final List<Question> questions;
    private final Map<String, Question> byId = new LinkedHashMap<>();

    private FakeQuestionRepository(CurriculumIndex curriculum, List<Question> questions) {
        this.curriculum = curriculum;
        this.questions = List.copyOf(questions);
        for (Question q : questions) byId.put(q.id(), q);
    }

    public static FakeQuestionRepository standard() {
        List<CurriculumModule> modules = List.of(
                new CurriculumModule("ALG101", "Algebra Drill", 1, 1, "mathematics", "Multiple choice only."),
                new CurriculumModule("NUM101", "Numeric Entry", 3, 1, "mathematics", "One numeric question."),
                new CurriculumModule("NUM301", "Numerical Methods", 3, 1, "mathematics", "Numeric entry only."),
                new CurriculumModule("BIN101", "Binary Logic", 1, 2, "physics", "True or false only."),
                new CurriculumModule("CSC201", "Programming II", 2, 1, "programming", "Multiple choice."),
                new CurriculumModule("TEL301", "Telecommunications", 3, 1, "telecom", "Multiple choice."),
                new CurriculumModule("ELE301", "Electronics III", 3, 2, "electrical", "Multiple choice.")
        );

        List<Question> questions = new ArrayList<>();
        questions.add(mc("ALG101-001", 1, 1, "ALG101", "Algebra Drill", 1,
                "What is 2 + 2?", List.of("3", "4", "5", "6"), 1));
        questions.add(mc("ALG101-002", 1, 1, "ALG101", "Algebra Drill", 1,
                "What is 3 x 3?", List.of("6", "9", "12", "15"), 1));
        questions.add(mc("ALG101-003", 1, 1, "ALG101", "Algebra Drill", 1,
                "What is 10 - 7?", List.of("2", "3", "4", "5"), 1));
        questions.add(numeric("NUM301-001", 3, 1, "NUM301", "Numerical Methods", 2,
                "What is 2 to the power of 10?", 1024.0, 0.0));
        questions.add(numeric("NUM101-001", 3, 1, "NUM101", "Numeric Entry", 2,
                "What is the square root of 81?", 9.0, 0.01));
        questions.add(tf("BIN101-001", 1, 2, "BIN101", "Binary Logic", 1,
                "A NAND gate outputs 0 only when both inputs are 1.", 0));
        questions.add(tf("BIN101-002", 1, 2, "BIN101", "Binary Logic", 1,
                "In Boolean algebra, A AND 1 equals A.", 0));
        questions.add(mc("CSC201-001", 2, 1, "CSC201", "Programming II", 3,
                "Which structure is first-in, first-out?", List.of("Stack", "Queue", "Tree", "Graph"), 1));
        questions.add(mc("CSC201-002", 2, 1, "CSC201", "Programming II", 3,
                "Which sort is O(n log n) on average?", List.of("Bubble", "Insertion", "Merge", "Selection"), 2));
        questions.add(mc("TEL301-001", 3, 1, "TEL301", "Telecommunications", 2,
                "Antenna gain relative to an isotropic radiator is expressed in:",
                List.of("dBi", "dBm", "Hz", "Ohm"), 0));
        questions.add(mc("ELE301-001", 3, 2, "ELE301", "Electronics III", 4,
                "A silicon diode conducts mainly in:", List.of("Both directions", "Reverse only", "Forward only", "Neither"), 2));
        questions.add(mc("ELE301-002", 3, 2, "ELE301", "Electronics III", 4,
                "A bipolar transistor has how many terminals?", List.of("2", "3", "4", "5"), 1));

        CurriculumIndex index = new CurriculumIndex(1, "Test Institute",
                "Synthetic curriculum used by the automated test suite.", modules);
        return new FakeQuestionRepository(index, questions);
    }

    private static Question mc(String id, int year, int semester, String moduleId, String moduleName,
                               int difficulty, String prompt, List<String> options, int correct) {
        return new Question(id, year, semester, moduleId, moduleName, "Chapter " + id, "Outcome " + id,
                "general", difficulty, QuestionType.MULTIPLE_CHOICE, prompt, options, correct,
                null, null, "Because " + id + " is authored for the test bank.",
                "test:" + id, "reviewed", 1);
    }

    private static Question tf(String id, int year, int semester, String moduleId, String moduleName,
                               int difficulty, String prompt, int correct) {
        return new Question(id, year, semester, moduleId, moduleName, "Chapter " + id, "Outcome " + id,
                "general", difficulty, QuestionType.TRUE_FALSE, prompt, List.of("True", "False"), correct,
                null, null, "Because " + id + " is authored for the test bank.",
                "test:" + id, "reviewed", 1);
    }

    private static Question numeric(String id, int year, int semester, String moduleId, String moduleName,
                                    int difficulty, String prompt, double value, double tolerance) {
        return new Question(id, year, semester, moduleId, moduleName, "Chapter " + id, "Outcome " + id,
                "general", difficulty, QuestionType.NUMERIC, prompt, List.of(), null,
                value, tolerance, "Because " + id + " is authored for the test bank.",
                "test:" + id, "reviewed", 1);
    }

    @Override
    public CurriculumIndex curriculum() {
        return curriculum;
    }

    @Override
    public List<Question> all() {
        return questions;
    }

    @Override
    public Optional<Question> byId(String id) {
        return Optional.ofNullable(byId.get(id));
    }

    @Override
    public List<Question> query(QuestionFilter filter) {
        return questions.stream().filter(filter::matches).toList();
    }

    @Override
    public List<String> validationErrors() {
        return List.of();
    }

    @Override
    public int size() {
        return questions.size();
    }
}
