package com.mohamedbenzraidi.proconnect.recommendation.dto;

import com.mohamedbenzraidi.proconnect.opportunity.WorkArrangement;
import com.mohamedbenzraidi.proconnect.recommendation.entity.CareerPreference;

import java.util.List;

public record CareerPreferenceDto(
        List<String> preferredLocations,
        List<String> preferredEmploymentTypes,
        List<WorkArrangement> preferredWorkArrangements,
        List<String> targetRoles,
        List<String> areasOfInterest
) {
    public static CareerPreferenceDto fromEntity(
            CareerPreference preference
    ) {
        return new CareerPreferenceDto(
                preference.getPreferredLocations(),
                preference.getPreferredEmploymentTypes(),
                preference.getPreferredWorkArrangements(),
                preference.getTargetRoles(),
                preference.getAreasOfInterest()
        );
    }

    public static CareerPreferenceDto empty(){
        return new CareerPreferenceDto(
                List.of(),
                List.of(),
                List.of(),
                List.of(),
                List.of()
        );
    }
}
