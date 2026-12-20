package com.mohamedbenzraidi.proconnect.recommendation.entity;

import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingTextBuilder;
import jakarta.persistence.Column;
import jakarta.persistence.MappedSuperclass;
import jakarta.persistence.Version;
import lombok.Getter;
import org.hibernate.annotations.Array;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;

@Getter
@MappedSuperclass
public abstract class BaseEmbedding {

    public static final int VECTOR_DIMENSIONS = 768;

    @JdbcTypeCode(SqlTypes.VECTOR)
    @Array(length = VECTOR_DIMENSIONS)
    @Column(
            name = "embedding",
            nullable = false,
            columnDefinition = "vector(768)"
    )
    private float[] embedding;

    @Column(name = "content_hash", nullable = false, length = 64)
    private String contentHash;

    @Column(nullable = false, length = 100)
    private String model;

    @Column(nullable = false)
    private int dimensions;

    @Column(name = "task_type", nullable = false, length = 50)
    private String taskType;

    @Column(name = "text_version", nullable = false, length = 20)
    private String textVersion;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    private long versions;

    protected BaseEmbedding(){}

    public void replace(
            float[] embedding,
            String contentHash,
            String model
    ){
        validateEmbedding(embedding);

        if(contentHash == null || !contentHash.matches("[0-9a-f]{64}")){
            throw new IllegalArgumentException(
                    "Invalid embedding content hash"
            );
        }

        if(model == null || model.isBlank()){
            throw new IllegalArgumentException(
                    "Embedding model cannot be empty"
            );
        }

        this.embedding = embedding.clone();
        this.contentHash = contentHash;
        this.model = model;
        this.dimensions = embedding.length;
        this.taskType = "SEMANTIC_SIMILARITY";
        this.textVersion = EmbeddingTextBuilder.TEXT_VERSION;
        this.updatedAt = Instant.now();
    }

    private void validateEmbedding(float[] embedding) {
        if(embedding == null || embedding.length != VECTOR_DIMENSIONS){
            throw new IllegalArgumentException(
                    "Expected " + VECTOR_DIMENSIONS
                            + " embedding dimensions"
            );
        }

        boolean nonZero = false;

        for (float value : embedding){
            if(!Float.isFinite(value)){
                throw new IllegalArgumentException(
                        "Embedding contains invalid values"
                );
            }

            if(value != 0.0f){
                nonZero = true;
            }
        }

        if(!nonZero){
            throw new IllegalArgumentException(
                    "Embedding vector cannot be zero"
            );
        }
    }


}
