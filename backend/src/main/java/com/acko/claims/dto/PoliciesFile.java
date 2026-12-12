package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Seed file wrappers. Same field names as the official JSON files. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PoliciesFile(String today, List<PolicyDto> policies) {
}
