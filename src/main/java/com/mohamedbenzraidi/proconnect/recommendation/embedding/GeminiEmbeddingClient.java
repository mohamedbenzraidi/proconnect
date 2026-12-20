package com.mohamedbenzraidi.proconnect.recommendation.embedding;

import com.mohamedbenzraidi.proconnect.ai.exception.AiProviderException;
import com.mohamedbenzraidi.proconnect.ai.exception.AiTemporaryException;
import io.github.resilience4j.bulkhead.annotation.Bulkhead;
import io.github.resilience4j.circuitbreaker.annotation.CircuitBreaker;
import io.github.resilience4j.retry.annotation.Retry;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.ResourceAccessException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.time.Duration;
import java.util.List;
import java.util.Map;

@Component
public class GeminiEmbeddingClient implements EmbeddingClient{

    private final RestClient client;
    private final String model;
    private final int dimensions;

    public GeminiEmbeddingClient(
            @Value("${gemini.api.key}")
            String apiKey,

            @Value("${recommendation.embedding.model}")
            String model,

            @Value("${recommendation.embedding.dimensions}")
            int dimensions,

            @Value("${recommendation.embedding.connect-timeout}")
            Duration connectTimeout,

            @Value("${recommendation.embedding.read-timeout}")
            Duration readTimeout
    ){

        if(model == null || model.isBlank()){
            throw new IllegalArgumentException(
                    "Embedding model must be configured"
            );
        }

        if(dimensions <= 0){
            throw new IllegalArgumentException(
                    "Embedding dimensions must be positive"
            );
        }

        this.model = model;
        this.dimensions = dimensions;


        SimpleClientHttpRequestFactory requestFactory = new SimpleClientHttpRequestFactory();

        requestFactory.setConnectTimeout(connectTimeout);
        requestFactory.setReadTimeout(readTimeout);

        this.client = RestClient.builder()
                .baseUrl(
                        "https://generativelanguage.googleapis.com/v1beta"
                )
                .defaultHeader("x-goog-api-key", apiKey)
                .requestFactory(requestFactory)
                .build();
    }

    @Override
    @Retry(name = "geminiEmbedding")
    @CircuitBreaker(name = "geminiEmbedding")
    @Bulkhead(name = "geminiEmbedding")
    public float[] generateEmbedding(String text) {
        if(text == null || text.isBlank()){
            throw new IllegalArgumentException(
                    "Embedding text cannot be empty"
            );
        }

        Map<String, Object> requestBody = Map.of(
                "model", "models/" + model,
                "content", Map.of(
                        "parts", List.of(
                                Map.of("text", text)
                        )
                ),
                "taskType", "SEMANTIC_SIMILARITY",
                "outputDimensionality", dimensions
        );

        try{
            EmbeddingResponse response = client.post()
                    .uri(
                            "/models/{model}:embedContent",
                            model
                    )
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(EmbeddingResponse.class);

            return extractEmbedding(response);
        } catch (RestClientResponseException e){
            int status = e.getStatusCode().value();


            if (status == 500
                    || status == 502
                    || status == 503
                    || status == 504) {

                throw new AiTemporaryException(
                        "Embedding provider temporarily unavailable",
                        null
                );
            }

            if (status == 429) {

                throw new AiProviderException(
                        "Embedding provider quota exceeded",
                        null
                );
            }

            throw new AiProviderException(
                    "Embedding request rejected. HTTP status: " + status,
                    null
            );


        } catch (ResourceAccessException e){
            throw new AiTemporaryException(
                    "Could not communicate with embedding provider",
                    e
            );
        } catch (RestClientException e){
            throw new AiProviderException(
                    "Invalid response from embedding provider",
                    null
            );
        }
    }


    private float[] extractEmbedding(EmbeddingResponse response){
        if (response == null
                || response.embedding() == null
                || response.embedding().values() == null) {

            throw new AiProviderException(
                    "Embedding provider returned an empty response",
                    null
            );
        }

        List<Double> values = response.embedding().values();

        if(values.size() != dimensions){
            throw new AiProviderException(
                    "Unexpected embedding dimensions: "
                            + values.size(),
                    null
            );
        }

        float[] vector = new float[dimensions];

        double squaredNorm = 0.0;

        for(int i = 0; i < dimensions; i++){
            Double value = values.get(i);

            if(value == null || !Double.isFinite(value)){
                throw new AiProviderException(
                        "Invalid embedding value",
                        null
                );
            }

            vector[i] = value.floatValue();

            if(!Float.isFinite(vector[i])){
                throw new AiProviderException(
                        "Invalid embedding value",
                        null
                );
            }

            squaredNorm += (double) vector[i] * vector[i];
        }

        if(squaredNorm == 0.0){
            throw new AiProviderException(
                    "Embedding provider returned a zero vector",
                    null
            );
        }

        return vector;
    }

    @Override
    public String getModel() {
        return model;
    }

    @Override
    public int getDimensions() {
        return dimensions;
    }

    private record EmbeddingResponse(
            EmbeddingData embedding
    ){}

    private record EmbeddingData(
            List<Double> values
    ){}






}
