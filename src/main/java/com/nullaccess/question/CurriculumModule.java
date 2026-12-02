package com.nullaccess.question;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;

@JsonIgnoreProperties(ignoreUnknown = true)
public record CurriculumModule(
        String id,
        String name,
        int year,
        int semester,
        String family,
        String description
) {
}
