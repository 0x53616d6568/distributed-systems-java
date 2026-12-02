package com.nullaccess.question;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CurriculumIndex(
        int version,
        String institution,
        String note,
        List<CurriculumModule> modules
) {
    public CurriculumIndex {
        modules = modules == null ? List.of() : List.copyOf(modules);
    }
}
