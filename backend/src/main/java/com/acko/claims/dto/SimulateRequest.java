package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.LocalDate;
import java.util.List;

/**
 * Body for POST /api/customer/simulate — the pre-submission financial
 * simulator. Same privacy gate as filing (policy_no + reg_no must match).
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SimulateRequest(
        String policyNo,
        String regNo,
        String claimType,
        LocalDate incidentDate,
        List<EstimateLineDto> estimate) {
}
