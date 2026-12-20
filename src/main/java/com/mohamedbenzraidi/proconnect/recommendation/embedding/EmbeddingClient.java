package com.mohamedbenzraidi.proconnect.recommendation.embedding;

public interface EmbeddingClient {

    float[] generateEmbedding(String text);

    String getModel();

    int getDimensions();


}
