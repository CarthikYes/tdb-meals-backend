package com.tdb.meals.centre.api;

import com.tdb.meals.centre.domain.Centre;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Instant;

public final class CentreDtos {

    private CentreDtos() {
    }

    public record CreateCentreRequest(
            @NotBlank(message = "Centre code is required")
            @Size(max = 32, message = "Centre code must be at most 32 characters")
            String code,
            @NotBlank(message = "Centre name is required")
            @Size(max = 150, message = "Centre name must be at most 150 characters")
            String name,
            @NotBlank(message = "Centre location is required")
            @Size(max = 150, message = "Centre location must be at most 150 characters")
            String location
    ) {
    }

    public record CentreResponse(
            Long id,
            String code,
            String name,
            String location,
            Instant createdAt
    ) {
        public static CentreResponse from(Centre centre) {
            return new CentreResponse(
                    centre.getId(),
                    centre.getCode(),
                    centre.getName(),
                    centre.getLocation(),
                    centre.getCreatedAt()
            );
        }
    }
}
