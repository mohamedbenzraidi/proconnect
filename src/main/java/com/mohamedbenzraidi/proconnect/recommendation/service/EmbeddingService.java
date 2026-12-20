package com.mohamedbenzraidi.proconnect.recommendation.service;

import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingClient;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingRefreshResult;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingSnapshot;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingTarget;
import com.mohamedbenzraidi.proconnect.recommendation.entity.BaseEmbedding;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.Optional;
import java.util.UUID;

@Service
public class EmbeddingService {
    private final EmbeddingPersistenceService persistenceService;

    private final EmbeddingClient embeddingClient;

    private final boolean enabled;

    public EmbeddingService(
            EmbeddingPersistenceService persistenceService,
            EmbeddingClient embeddingClient,

            @Value("${recommendation.embedding.enabled:false}")
            boolean enabled
    ){
        this.persistenceService = persistenceService;
        this.embeddingClient = embeddingClient;
        this.enabled = enabled;

        if(embeddingClient.getDimensions() != BaseEmbedding.VECTOR_DIMENSIONS){
            throw new IllegalStateException(
                    "Configured embedding dimensions do not "
                            + "match the database schema"
            );
        }
    }

    public EmbeddingRefreshResult refreshProfile(UUID profileId){
        return refresh(EmbeddingTarget.PROFILE, profileId);
    }

    public EmbeddingRefreshResult refreshOpportunity(UUID opportunityId){
        return refresh(EmbeddingTarget.OPPORTUNITY, opportunityId);
    }

    private EmbeddingRefreshResult refresh(EmbeddingTarget target, UUID entityId){
        if(!enabled){
            return EmbeddingRefreshResult.DISABLED;
        }

        Optional<EmbeddingSnapshot> prepared = persistenceService.prepare(target, entityId);

        if(prepared.isEmpty()){
            return EmbeddingRefreshResult.NOT_FOUND;
        }

        EmbeddingSnapshot snapshot = prepared.get();

        if(!snapshot.hasContent()){
            return persistenceService.persistIfCurrent(snapshot, null);
        }

        if (snapshot.isUnchanged()){
            return EmbeddingRefreshResult.UNCHANGED;
        }

        float[] vector = embeddingClient.generateEmbedding(snapshot.text());

        return persistenceService.persistIfCurrent(snapshot, vector);

    }


}
