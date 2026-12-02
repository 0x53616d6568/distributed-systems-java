package com.nullaccess.question;

import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the authored curriculum bank. A broken bank is a deployment error, so
 * these assertions mirror the startup validator and add coverage checks.
 */
class QuestionBankTest {

    private static JsonQuestionRepository repository;

    @BeforeAll
    static void load() {
        repository = new JsonQuestionRepository(new ObjectMapper().findAndRegisterModules());
        repository.load();
    }

    @Test
    void bankLoadsWithoutValidationErrors() {
        assertThat(repository.validationErrors()).isEmpty();
        assertThat(repository.size()).isEqualTo(140);
        assertThat(repository.curriculum().modules()).hasSize(33);
    }

    @Test
    void everyAcademicYearIsCovered() {
        Map<Integer, Long> byYear = repository.all().stream()
                .collect(Collectors.groupingBy(Question::academicYear, Collectors.counting()));

        assertThat(byYear).containsKeys(1, 2, 3);
        assertThat(byYear.get(1)).isEqualTo(42L);
        assertThat(byYear.get(2)).isEqualTo(46L);
        assertThat(byYear.get(3)).isEqualTo(52L);
        assertThat(byYear.values().stream().mapToLong(Long::longValue).sum()).isEqualTo(140);
    }

    @Test
    void everyModuleHasAtLeastOneQuestion() {
        Map<String, Long> byModule = repository.all().stream()
                .collect(Collectors.groupingBy(Question::moduleId, Collectors.counting()));

        for (CurriculumModule module : repository.curriculum().modules()) {
            assertThat(byModule.getOrDefault(module.id(), 0L))
                    .as("module %s", module.id())
                    .isGreaterThan(0L);
        }
    }

    @Test
    void idsAreUniqueAndReviewed() {
        Set<String> ids = new HashSet<>();
        for (Question q : repository.all()) {
            assertThat(ids.add(q.id())).as("duplicate id %s", q.id()).isTrue();
            assertThat(q.isReviewed()).as("%s must be reviewed", q.id()).isTrue();
            assertThat(q.version()).isGreaterThanOrEqualTo(1);
        }
    }

    @Test
    void everyQuestionCarriesTeachingMetadata() {
        for (Question q : repository.all()) {
            assertThat(q.prompt()).as("%s prompt", q.id()).isNotBlank();
            assertThat(q.explanation()).as("%s explanation", q.id()).isNotBlank();
            assertThat(q.chapter()).as("%s chapter", q.id()).isNotBlank();
            assertThat(q.learningOutcome()).as("%s outcome", q.id()).isNotBlank();
            assertThat(q.sourceReference()).as("%s source", q.id()).isNotBlank();
            assertThat(q.difficulty()).isBetween(1, 4);
            assertThat(q.moduleName()).as("%s module name", q.id()).isNotBlank();
        }
    }

    @Test
    void questionFormatsAreStructurallyValid() {
        for (Question q : repository.all()) {
            switch (q.type()) {
                case MULTIPLE_CHOICE -> {
                    assertThat(q.options()).as("%s options", q.id()).hasSize(4);
                    assertThat(q.correctOption()).isNotNull().isBetween(0, 3);
                }
                case TRUE_FALSE -> {
                    assertThat(q.options()).as("%s options", q.id()).hasSize(2);
                    assertThat(q.correctOption()).isNotNull().isBetween(0, 1);
                }
                case NUMERIC -> {
                    assertThat(q.correctValue()).as("%s value", q.id()).isNotNull();
                    assertThat(q.tolerance()).as("%s tolerance", q.id()).isNotNull().isGreaterThanOrEqualTo(0);
                }
            }
        }
    }

    @Test
    void allThreeAnswerFormatsArePresent() {
        Map<QuestionType, Long> byType = repository.all().stream()
                .collect(Collectors.groupingBy(Question::type, Collectors.counting()));

        assertThat(byType.getOrDefault(QuestionType.MULTIPLE_CHOICE, 0L)).isGreaterThan(100);
        assertThat(byType.getOrDefault(QuestionType.TRUE_FALSE, 0L)).isGreaterThanOrEqualTo(4);
        assertThat(byType.getOrDefault(QuestionType.NUMERIC, 0L)).isGreaterThanOrEqualTo(4);
    }

    @Test
    void numericAnswersHaveUsableTolerances() {
        repository.all().stream()
                .filter(q -> q.type() == QuestionType.NUMERIC)
                .forEach(q -> {
                    assertThat(Double.isFinite(q.correctValue())).isTrue();
                    assertThat(q.tolerance()).isLessThan(Math.abs(q.correctValue()) + 1);
                });
    }

    @Test
    void filterByYearReturnsOnlyThatYear() {
        QuestionFilter filter = new QuestionFilter(Set.of(1), Set.of(), Set.of(), 1, 4);
        var results = repository.query(filter);

        assertThat(results).hasSize(42);
        assertThat(results).allMatch(q -> q.academicYear() == 1);
    }

    @Test
    void filterByModuleAndDifficultyNarrowsThePool() {
        QuestionFilter filter = new QuestionFilter(Set.of(1, 2, 3), Set.of(1, 2), Set.of("MTH101"), 1, 2);
        var results = repository.query(filter);

        assertThat(results).isNotEmpty();
        assertThat(results).allMatch(q -> q.moduleId().equals("MTH101"));
        assertThat(results).allMatch(q -> q.difficulty() >= 1 && q.difficulty() <= 2);
    }

    @Test
    void byIdFindsAnAuthoredQuestion() {
        assertThat(repository.byId("MTH101-001")).isPresent();
        assertThat(repository.byId("NOPE")).isEmpty();
    }

    @Test
    void curriculumModuleIdsMatchQuestionModuleIds() {
        Set<String> known = repository.curriculum().modules().stream()
                .map(CurriculumModule::id).collect(Collectors.toSet());

        assertThat(repository.all()).allMatch(q -> known.contains(q.moduleId()));
    }
}
