package com.mohamedbenzraidi.proconnect.ai;

import com.mohamedbenzraidi.proconnect.ai.dto.JobMatchResponse;
import com.mohamedbenzraidi.proconnect.ai.dto.ProfileAnalysisResponse;
import com.mohamedbenzraidi.proconnect.common.cache.CacheNames;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AiAnalysisCacheService {

    private final AiClient aiClient;


    @Cacheable(
            cacheNames = CacheNames.AI_PROFILE_REVIEWS,
            key = "#p0",
            sync = true
    )
    public ProfileAnalysisResponse analyzeProfile(String cacheKey, String prompt){
        return aiClient.generateJson(prompt, ProfileAnalysisResponse.class);
    }


    @Cacheable(
            cacheNames = CacheNames.AI_JOB_MATCHES,
            key = "#p0",
            sync = true
    )
    public JobMatchResponse matchOpportunity(String cacheKey, String prompt){
        return aiClient.generateJson(prompt, JobMatchResponse.class);
    }



}
