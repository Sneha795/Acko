package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/**
 * Part C exact response contract for POST /api/admin/run-sla:
 * {"actions": [{"claim_id": "...", "action": "..."}]}.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record SlaRunResponse(List<Action> actions) {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Action(String claimId, String action) {
    }
}
