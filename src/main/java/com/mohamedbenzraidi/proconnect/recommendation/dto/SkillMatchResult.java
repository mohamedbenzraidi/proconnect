package com.mohamedbenzraidi.proconnect.recommendation.dto;

import java.util.List;

public record SkillMatchResult(
        Double score,
        List<String> matchingSkills,
        List<String> missingSkills,
        List<String> matchingPreferredSkills,
        List<String> missingPreferredSkills
) {}
