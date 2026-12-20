package com.mohamedbenzraidi.proconnect.recommendation.service;


import com.mohamedbenzraidi.proconnect.opportunity.OpportunityRepository;
import com.mohamedbenzraidi.proconnect.profile.ProfileRepository;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingTarget;
import com.mohamedbenzraidi.proconnect.recommendation.listener.EmbeddingRefreshListener;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.annotation.Profile;
import org.springframework.context.event.EventListener;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.UUID;

@Slf4j
@Component
@RequiredArgsConstructor
@Profile("dev & !prod")
@ConditionalOnProperty(
        name = "recommendation.embedding.backfill.enabled",
        havingValue = "true"
)
public class EmbeddingBackfill {

    private final ProfileRepository profileRepository;

    private final OpportunityRepository opportunityRepository;

    private final EmbeddingRefreshListener refreshListener;


    @EventListener(ApplicationReadyEvent.class)
    public void backfill(){

        List<UUID> profileIds = profileRepository.findDemoProfileIds(PageRequest.of(0,25));
        List<UUID> opportunityIds = opportunityRepository.findDemoOpportunityIds(PageRequest.of(0, 25));

        log.info(
                "Queuing embedding backfill: {} profiles, {} opportunities",
                profileIds.size(),
                opportunityIds.size()
        );

        for(UUID profileId : profileIds){
            refreshListener.submit(
                    EmbeddingTarget.PROFILE,
                    profileId
            );
        }

        for(UUID opportunityId : opportunityIds){
            refreshListener.submit(
                    EmbeddingTarget.OPPORTUNITY,
                    opportunityId
            );
        }


    }




}
