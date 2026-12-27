package com.mohamedbenzraidi.proconnect.recommendation.service;

import com.mohamedbenzraidi.proconnect.common.exception.ApiException;
import com.mohamedbenzraidi.proconnect.opportunity.OpportunityRepository;
import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.RecommendationMode;
import com.mohamedbenzraidi.proconnect.recommendation.dto.SimilarOpportunityDto;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingClient;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingFingerprint;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingTextBuilder;
import com.mohamedbenzraidi.proconnect.recommendation.entity.OpportunityEmbedding;
import com.mohamedbenzraidi.proconnect.recommendation.repository.OpportunityEmbeddingRepository;
import com.mohamedbenzraidi.proconnect.recommendation.util.SimilarityUtils;
import com.mohamedbenzraidi.proconnect.recommendation.util.SkillNormalizer;
import com.mohamedbenzraidi.proconnect.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class SimilarOpportunityService {

    private final OpportunityRepository opportunityRepository;
    private final OpportunityEmbeddingRepository embeddingRepository;
    private final EmbeddingTextBuilder textBuilder;
    private final EmbeddingClient embeddingClient;
    private final SkillNormalizer skillNormalizer;
    private final EmbeddingFingerprint fingerprint;

    @Value("${recommendation.embedding.enabled:false}")
    private boolean embeddingEnabled;

    public List<SimilarOpportunityDto> getSimilar(User user, UUID opportunityId, int limit){
        limit = Math.max(1, Math.min(limit, 20));

        OpportunityDto source =  opportunityRepository.findById(opportunityId)
                .map(OpportunityDto::fromEntity)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Opportunité introuvable"
                ));

        List<OpportunityDto> candidates = opportunityRepository
                .findEligibleOpportunities(user.getId(), Instant.now())
                .stream()
                .filter(o -> !o.getId().equals(opportunityId))
                .map(OpportunityDto::fromEntity)
                .toList();

        Map<UUID, OpportunityEmbedding> embeddings = new HashMap<>();

        if(embeddingEnabled){
            List<UUID> ids = new ArrayList<>(
                    candidates.stream().map(OpportunityDto::id).toList()
            );

            ids.add(opportunityId);

            embeddingRepository.findAllById(ids)
                    .forEach(e -> embeddings.put(e.getOpportunityId(), e));
        }

        OpportunityEmbedding sourceEmbedding = embeddings.get(opportunityId);

        boolean sourceValid = isValid(source, sourceEmbedding);

        Set<String> sourceSkills = getSkills(source);


        return candidates.stream()
                .map(candidate -> {
                    Double skillScore = SimilarityUtils.jaccard(
                            sourceSkills,
                            getSkills(candidate)
                    );

                    OpportunityEmbedding candidateEmbedding = embeddings.get(candidate.id());

                    Double semanticScore = null;

                    if(sourceValid && isValid(candidate, candidateEmbedding)){
                        semanticScore = SimilarityUtils.cosine(
                                sourceEmbedding.getEmbedding(),
                                candidateEmbedding.getEmbedding()
                        );
                    }

                    Double score = SimilarityUtils.weighted(
                            skillScore, 0.40,
                            semanticScore, 0.60
                    );

                    if(score == null || score <= 0){
                        return null;
                    }

                    return new SimilarOpportunityDto(
                            candidate,
                            SimilarityUtils.round(score),
                            skillScore,
                            semanticScore,
                            semanticScore != null
                                    ? RecommendationMode.HYBRID
                                    : RecommendationMode.RULE_BASED
                    );

                })
                .filter(Objects::nonNull)
                .sorted(Comparator
                        .comparingDouble(SimilarOpportunityDto::similarityScore)
                        .reversed()
                        .thenComparing(dto -> dto.opportunity().id())
                )
                .limit(limit)
                .toList();
    }


    private Set<String> getSkills(OpportunityDto opportunity){
        Set<String> skills = new HashSet<>(skillNormalizer.parseSkills(opportunity.requiredSkills()));
        skills.addAll(skillNormalizer.parseSkills(opportunity.preferredSkills()));

        return skills;
    }


    private boolean isValid(OpportunityDto opportunity, OpportunityEmbedding embedding){
        if(!embeddingEnabled || embedding == null){
            return false;
        }

        String expectedHash = fingerprint.generate(
                textBuilder.buildOpportunityText(opportunity),
                embeddingClient.getModel(),
                embedding.getDimensions()
        );

        return Objects.equals(
                embedding.getContentHash(), expectedHash
        )
                && Objects.equals(
                embedding.getModel(), embeddingClient.getModel()
        )
                && Objects.equals(
                embedding.getDimensions(), embeddingClient.getDimensions()
        )
                && "SEMANTIC_SIMILARITY".equals(
                String.valueOf(embedding.getTaskType())
        )
                && EmbeddingTextBuilder.TEXT_VERSION.equals(
                embedding.getTextVersion()
        );
    }
}
