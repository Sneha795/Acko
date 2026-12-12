package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import java.time.LocalDate;

/** Same shape as a policies.json entry. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record PolicyDto(
        String policyNo,
        String holderFirstName,
        String city,
        VehicleDto vehicle,
        Integer idvInr,
        LocalDate startDate,
        LocalDate endDate,
        Boolean zeroDepAddon,
        Integer ncbPercent,
        Integer baseOdPremiumInr) {
}
