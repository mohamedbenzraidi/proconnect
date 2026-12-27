package com.mohamedbenzraidi.proconnect.recommendation.event;

import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingTarget;

import java.util.UUID;

public record EmbeddingRefreshEvent(
        EmbeddingTarget target,
        UUID entityId
) {}
