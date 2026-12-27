package com.mohamedbenzraidi.proconnect.recommendation.scoring;

import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.profile.Profile;
import com.mohamedbenzraidi.proconnect.recommendation.dto.CareerPreferenceDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.SemanticMatchResult;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingClient;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingFingerprint;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingTextBuilder;
import com.mohamedbenzraidi.proconnect.recommendation.repository.OpportunityEmbeddingRepository;
import com.mohamedbenzraidi.proconnect.recommendation.repository.SemanticSimilarityProjection;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Component
@Transactional(readOnly = true)
public class SemanticSimilarityScorer {

    private final OpportunityEmbeddingRepository repository;
    private final EmbeddingTextBuilder textBuilder;
    private final EmbeddingFingerprint fingerprint;
    private final EmbeddingClient embeddingClient;
    private final boolean enabled;

    public SemanticSimilarityScorer(
            OpportunityEmbeddingRepository repository,

            EmbeddingTextBuilder textBuilder,

            EmbeddingFingerprint fingerprint,

            EmbeddingClient embeddingClient,

            @Value("${recommendation.embedding.enabled:false}")
            boolean enabled
    ){
        this.repository = repository;

        this.textBuilder = textBuilder;

        this.fingerprint = fingerprint;

        this.embeddingClient = embeddingClient;

        this.enabled = enabled;
    }

    public Map<UUID, SemanticMatchResult> scoreAll(
            Profile profile,
            CareerPreferenceDto prefrences,
            List<OpportunityDto> opportunities
    ){
        if(!enabled || profile == null || profile.getId() == null || opportunities == null || opportunities.isEmpty()){
            return Map.of();
        }

        String profileText = textBuilder.buildProfileText(profile, prefrences);

        if(profileText.isBlank()){
            return Map.of();
        }

        String profileHash = generateHash(profileText);

        Map<UUID, String> opportunityHashes = buildOpportunityHashes(opportunities);

        if(opportunityHashes.isEmpty()){
            return Map.of();
        }

        List<SemanticSimilarityProjection> similarities = repository.findSimilarities(
                profile.getId(),
                profileHash,
                embeddingClient.getModel(),
                embeddingClient.getDimensions(),
                EmbeddingTextBuilder.TEXT_VERSION,
                opportunityHashes.keySet()
        );

        Map<UUID, SemanticMatchResult> results = new HashMap<>();

        for(SemanticSimilarityProjection similarity : similarities){
            UUID opportunityId = similarity.getOpportunityId();
            String expectedHash = opportunityHashes.get(opportunityId);

            if(expectedHash == null || !expectedHash.equals(similarity.getContentHash())){
                continue;
            }

            SemanticMatchResult result = normalizeSimilarity(similarity.getCosineSimilarity());

            if(result.score() != null) {
                results.put(opportunityId, result);
            }
        }

        return Map.copyOf(results);
    }

    public SemanticMatchResult score(Profile profile, CareerPreferenceDto preferences, OpportunityDto opportunity){
        return scoreAll(profile, preferences, List.of(opportunity))
                .getOrDefault(opportunity.id(), SemanticMatchResult.unavailable());
    }

    private Map<UUID, String> buildOpportunityHashes(List<OpportunityDto> opportunities){
        Map<UUID, String> hashes = new HashMap<>();

        for(OpportunityDto opportunity : opportunities){
            if(opportunity == null || opportunity.id() == null){
                continue;
            }

            String text = textBuilder.buildOpportunityText(opportunity);

            if(text.isBlank()){
                continue;
            }

            hashes.put(opportunity.id(), generateHash(text));
        }

        return hashes;
    }

    private String generateHash(String text){
        return fingerprint.generate(text, embeddingClient.getModel(), embeddingClient.getDimensions());
    }

    static SemanticMatchResult normalizeSimilarity(Double similarity){

        if(similarity == null || !Double.isFinite(similarity)){
            return SemanticMatchResult.unavailable();
        }

        double boundedSimilarity = Math.max(
                -1.0,
                Math.min(1.0, similarity)
        );

        double score = Math.max(
                0.0,
                Math.min(100.0, boundedSimilarity * 100.0)
        );

        return new SemanticMatchResult(score, boundedSimilarity);
    }

}
