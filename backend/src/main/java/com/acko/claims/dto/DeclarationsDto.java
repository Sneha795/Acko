package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record DeclarationsDto(
        boolean driverHadValidLicence,
        boolean alcoholInvolved,
        boolean commercialUse,
        String cause) {
}
