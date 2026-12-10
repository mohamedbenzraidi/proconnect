package com.mohamedbenzraidi.proconnect.ai.dto;

import java.util.List;

public record ProfileAnalysisResponse(
        int profileScore,
        List<String> strengths,
        List<String> improvements,
        String suggestedHeadline,
        List<String> missingSkills
) {}
