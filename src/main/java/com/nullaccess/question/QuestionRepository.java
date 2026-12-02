package com.nullaccess.question;

import java.util.List;
import java.util.Optional;

public interface QuestionRepository {
    CurriculumIndex curriculum();

    List<Question> all();

    Optional<Question> byId(String id);

    List<Question> query(QuestionFilter filter);

    List<String> validationErrors();

    int size();
}
