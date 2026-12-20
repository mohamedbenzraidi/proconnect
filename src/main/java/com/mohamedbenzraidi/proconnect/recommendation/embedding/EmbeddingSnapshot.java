package com.mohamedbenzraidi.proconnect.recommendation.embedding;

import java.util.UUID;

public record EmbeddingSnapshot(
        EmbeddingTarget target,
        UUID entityId,
        String text,
        String contentHash,
        String storedHash
) {
    public boolean isUnchanged(){
        return storedHash != null && storedHash.equals(contentHash);
    }

    public boolean hasContent(){
        return text != null && !text.isBlank();
    }
}
