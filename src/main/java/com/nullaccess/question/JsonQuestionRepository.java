package com.nullaccess.question;

import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.annotation.PostConstruct;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.core.io.Resource;
import org.springframework.core.io.support.PathMatchingResourcePatternResolver;
import org.springframework.stereotype.Repository;

import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

@Repository
public class JsonQuestionRepository implements QuestionRepository {

    private static final Logger log = LoggerFactory.getLogger(JsonQuestionRepository.class);

    private final ObjectMapper mapper;
    private final List<Question> questions = new ArrayList<>();
    private final Map<String, Question> byId = new LinkedHashMap<>();
    private final List<String> validationErrors = new ArrayList<>();
    private CurriculumIndex curriculum = new CurriculumIndex(0, "", "", List.of());

    public JsonQuestionRepository(ObjectMapper mapper) {
        this.mapper = mapper;
    }

    @PostConstruct
    public void load() {
        PathMatchingResourcePatternResolver resolver = new PathMatchingResourcePatternResolver();
        try {
            Resource indexResource = resolver.getResource("classpath:questions/curriculum-index.json");
            try (InputStream in = indexResource.getInputStream()) {
                curriculum = mapper.readValue(in, CurriculumIndex.class);
            }

            List<Resource> yearFiles = new ArrayList<>(List.of(
                    resolver.getResources("classpath:questions/year-*.json")));
            yearFiles.sort(Comparator.comparing(Resource::getFilename, Comparator.nullsLast(String::compareTo)));

            for (Resource resource : yearFiles) {
                try (InputStream in = resource.getInputStream()) {
                    Question[] loaded = mapper.readValue(in, Question[].class);
                    for (Question q : loaded) {
                        questions.add(normalize(q));
                    }
                } catch (IOException ex) {
                    validationErrors.add("cannot parse " + resource.getFilename() + ": " + ex.getMessage());
                }
            }
            for (Question q : questions) {
                byId.put(q.id(), q);
            }
            validationErrors.addAll(QuestionValidator.validate(curriculum, questions));
        } catch (IOException ex) {
            validationErrors.add("cannot load question bank: " + ex.getMessage());
        }

        if (!validationErrors.isEmpty()) {
            String message = "Question bank validation failed (" + validationErrors.size() + " error(s)):\n  - "
                    + String.join("\n  - ", validationErrors);
            log.error(message);
            throw new IllegalStateException(message);
        }
        log.info("Question bank ready: {} questions across {} modules ({} years)",
                questions.size(), curriculum.modules().size(),
                curriculum.modules().stream().map(CurriculumModule::year).distinct().count());
    }

    private Question normalize(Question q) {
        CurriculumModule module = curriculum.modules().stream()
                .filter(m -> m.id().equals(q.moduleId())).findFirst().orElse(null);
        String moduleName = q.moduleName();
        if ((moduleName == null || moduleName.isBlank()) && module != null) {
            moduleName = module.name();
        }
        return new Question(q.id(), q.academicYear(), q.semester(), q.moduleId(), moduleName,
                q.chapter(), q.learningOutcome(), q.category(), q.difficulty(), q.type(),
                q.prompt(), q.options(), q.correctOption(), q.correctValue(), q.tolerance(),
                q.explanation(), q.sourceReference(), q.reviewStatus(), q.version());
    }

    @Override
    public CurriculumIndex curriculum() {
        return curriculum;
    }

    @Override
    public List<Question> all() {
        return List.copyOf(questions);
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
        return List.copyOf(validationErrors);
    }

    @Override
    public int size() {
        return questions.size();
    }
}
