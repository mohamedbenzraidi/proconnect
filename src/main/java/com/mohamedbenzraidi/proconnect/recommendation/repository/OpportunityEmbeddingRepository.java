package com.mohamedbenzraidi.proconnect.recommendation.repository;

import com.mohamedbenzraidi.proconnect.recommendation.entity.OpportunityEmbedding;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Collection;
import java.util.List;
import java.util.UUID;

public interface OpportunityEmbeddingRepository extends JpaRepository<OpportunityEmbedding, UUID> {

    @Query(value = """
        SELECT oe.opportunity_id AS "opportunityId", oe.content_hash AS "contentHash",
        1 - (pe.embedding <=> oe.embedding) AS "cosineSimilarity"
        FROM profile_embeddings pe
        JOIN opportunity_embeddings oe
            ON pe.model = oe.model 
            AND pe.dimensions = oe.dimensions
            AND pe.task_type = oe.task_type
            AND pe.text_version = oe.text_version
        WHERE pe.profile_id = :profileId
            AND pe.content_hash = :profileHash
            AND pe.model = :model
            AND pe.dimensions = :dimensions
            AND pe.task_type = 'SEMANTIC_SIMILARITY'
            AND pe.text_version = :textVersion
            AND oe.opportunity_id IN (:opportunityIds)
    """, nativeQuery = true)
    List<SemanticSimilarityProjection> findSimilarities(
            @Param("profileId")
            UUID profileId,

            @Param("profileHash")
            String profileHash,

            @Param("model")
            String model,

            @Param("dimensions")
            int dimensions,

            @Param("textVersion")
            String textVersion,

            @Param("opportunityIds")
            Collection<UUID> opportunityIds
    );




}
