package com.mohamedbenzraidi.proconnect.ai.dto;

import com.fasterxml.jackson.annotation.JsonAlias;
import java.util.List;

public record ProfileAnalysisResponse(
        int profileScore,
        // Accept Gemini's spelling while keeping the existing mobile response field.
        @JsonAlias("strengths") List<String> strenghts,
        List<String> improvements,
        String suggestedHeadline,
        List<String> missingSkills
) {}
