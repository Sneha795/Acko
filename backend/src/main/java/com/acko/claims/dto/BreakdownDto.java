package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.util.List;

/**
 * M-rule payout breakdown for a claim (Level 2). Every line shows the
 * depreciation slab applied; the total is capped at the IDV and reduced by
 * the compulsory deductible.
 */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record BreakdownDto(
        List<Line> lines,
        boolean zeroDepApplied,
        Integer idvInr,
        boolean idvCapApplied,
        Integer grossInr,
        Integer totalDepreciationInr,
        Integer afterDepreciationInr,
        Integer deductibleInr,
        Integer payableInr,
        String note) {

    @JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
    public record Line(
            String item,
            String partType,
            Integer grossInr,
            Integer depreciationPercent,
            Integer depreciationInr,
            Integer amountInr) {
    }
}
