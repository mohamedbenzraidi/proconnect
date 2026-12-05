package com.mohamedbenzraidi.proconnect.ai.dto;

import java.util.List;

public record ProfileAnalysisResponse(
        int profileScore,
        List<String> strenghts,
        List<String> improvements,
        String suggestedHeadline,
        List<String> missingSkills
) {}
