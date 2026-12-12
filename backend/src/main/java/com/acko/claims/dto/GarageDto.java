package com.acko.claims.dto;

import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

/** Same shape as a garages.json entry. */
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record GarageDto(String garageId, String name, String city, Boolean network) {
}
