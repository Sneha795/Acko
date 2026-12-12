package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.LocalDate;
import java.time.LocalDateTime;

/**
 * A previous claim that is the evidence behind a risk flag (e.g. the prior
 * claim that made this one a DUPLICATE_CLAIM, or the approved claims that
 * consumed the zero-dep quota). Display-only — never part of the rules.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record RelatedClaimDto(
        String claimId,
        String policyNo,
        String claimType,
        String status,
        LocalDate incidentDate,
        LocalDateTime reportedAt,
        Integer estimatedPayableInr,
        /** For duplicates: calendar days between the two incident dates. */
        Integer daysApart,
        /** Human-readable reason this claim is linked, e.g. "duplicate window". */
        String relation) {
}
