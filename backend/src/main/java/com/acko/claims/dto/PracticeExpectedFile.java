package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/** practice_expected.json wrapper — the Level 2 test oracle. */
@com.fasterxml.jackson.annotation.JsonIgnoreProperties(ignoreUnknown = true)
public record PracticeExpectedFile(List<Expected> expected) {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Expected(
            String claimId,
            String status,
            List<String> flags,
            Integer estimatedPayableInr,
            List<String> missingDocuments,
            List<String> notifications) {
    }
}
