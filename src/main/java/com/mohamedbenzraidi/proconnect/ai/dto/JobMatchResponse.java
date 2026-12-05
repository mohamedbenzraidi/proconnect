package com.mohamedbenzraidi.proconnect.ai.dto;

import java.util.List;

public record JobMatchResponse(
        double matchPercentage,
        String summary,
        List<String> matchingSkills,
        List<String> missingSkills,
        String recommendation
) {}
