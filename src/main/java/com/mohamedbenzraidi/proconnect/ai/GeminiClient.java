package com.mohamedbenzraidi.proconnect.ai;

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

import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.lang.reflect.RecordComponent;
import java.time.Duration;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Component
public class GeminiClient implements AiClient {

    private final RestClient client;
    private final ObjectMapper mapper;
    private final String model;


    public GeminiClient(
            @Value("${gemini.api.key}") String apiKey,
            @Value("${gemini.model}") String model,
            ObjectMapper objectMapper,
            @Value("${gemini.base-url:https://generativelanguage.googleapis.com/v1beta/models}") String baseUrl,
            @Value("${gemini.read-timeout:30s}") Duration readTimeout
    ) {
        this.mapper = objectMapper;
        this.model = model;

        SimpleClientHttpRequestFactory requestFactory =
                new SimpleClientHttpRequestFactory();

        requestFactory.setConnectTimeout(Duration.ofSeconds(5));
        requestFactory.setReadTimeout(readTimeout);

        this.client = RestClient.builder()
                .requestFactory(requestFactory)
                .baseUrl(baseUrl)
                .defaultHeader("x-goog-api-key", apiKey)
                .build();
    }

    @Override
    @Retry(name = "gemini")
    @CircuitBreaker(name = "gemini")
    @Bulkhead(name = "gemini")
    public <T> T generateJson(
            String prompt,
            Class<T> responseType
    ) {
        String rawJson = generateTextInternal(prompt, responseType);

        try {
            T result = mapper.readValue(rawJson, responseType);

            if (result == null) {
                throw new AiProviderException(
                        "AI returned an empty JSON result"
                );
            }

            return result;

        } catch (JacksonException e) {
            throw new AiProviderException(
                    "Could not parse the AI response", e
            );
        }
    }

    @Override
    @Retry(name = "gemini")
    @CircuitBreaker(name = "gemini")
    @Bulkhead(name = "gemini")
    public String generateText(String prompt) {
        return generateTextInternal(prompt, null);
    }

    /** Schéma Gemini d'un record : textes, nombres et listes de textes, tous obligatoires. */
    private static Map<String, Object> schemaOf(Class<?> recordType) {
        Map<String, Object> properties = new LinkedHashMap<>();
        for (RecordComponent component : recordType.getRecordComponents()) {
            Class<?> type = component.getType();
            properties.put(component.getName(),
                    type == String.class ? Map.of("type", "STRING")
                            : type == int.class ? Map.of("type", "INTEGER")
                            : type == double.class ? Map.of("type", "NUMBER")
                            : Map.of("type", "ARRAY", "items", Map.of("type", "STRING")));
        }
        return Map.of("type", "OBJECT", "properties", properties, "required", List.copyOf(properties.keySet()));
    }

    private String generateTextInternal(
            String prompt,
            Class<?> jsonType
    ) {

        // Sans schéma, le modèle se trompe parfois dans le nom d'un champ, et sa valeur est perdue.
        Map<String, Object> generationConfig = jsonType != null
                ? Map.of("responseMimeType", "application/json", "responseSchema", schemaOf(jsonType))
                : Map.of();

        Map<String, Object> requestBody = Map.of(
                "contents", List.of(
                        Map.of("parts", List.of(
                                Map.of("text", prompt)
                        ))
                ),
                "generationConfig", generationConfig
        );

        try {
            String response = client.post()
                    .uri("/{model}:generateContent", model)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);

            if (response == null || response.isBlank()) {
                throw new AiProviderException(
                        "AI provider returned an empty response"
                );
            }

            JsonNode root = mapper.readTree(response);

            JsonNode candidate = root.path("candidates").path(0);

            JsonNode parts = candidate.path("content")
                    .path("parts");

            StringBuilder generatedText = new StringBuilder();

            for (JsonNode part : parts) {

                if (part.path("thought").asBoolean(false)) {
                    continue;
                }

                JsonNode text = part.path("text");

                if (text.isString()) {
                    generatedText.append(text.asString());
                }
            }

            if (generatedText.toString().isBlank()) {
                throw new AiProviderException(
                        "AI provider returned no generated text"
                );
            }

            return generatedText.toString();

        } catch (RestClientResponseException e) {

            int status = e.getStatusCode().value();

            if (status == 500 || status == 502
                    || status == 503 || status == 504) {

                throw new AiTemporaryException(
                        "AI provider temporarily unavailable", e
                );
            }

            throw new AiProviderException(
                    "AI provider rejected the request", e
            );

        } catch (ResourceAccessException e) {

            throw new AiTemporaryException(
                    "Could not communicate with the AI provider", e
            );

        } catch (RestClientException e) {
            // ex. délai de lecture dépassé pendant la réception du corps de la réponse
            throw new AiTemporaryException(
                    "Could not read the AI provider response", e
            );

        } catch (JacksonException e) {

            throw new AiProviderException(
                    "Invalid response from the AI provider", e
            );
        }
    }
}