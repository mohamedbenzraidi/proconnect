package com.mohamedbenzraidi.proconnect.recommendation.dto;

public record SemanticMatchResult(
        Double score,
        Double cosineSimilarity
) {

    public static SemanticMatchResult unavailable(){
        return new SemanticMatchResult(null, null);
    }

}
