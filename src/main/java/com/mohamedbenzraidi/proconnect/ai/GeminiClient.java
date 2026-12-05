package com.mohamedbenzraidi.proconnect.ai;

import com.mohamedbenzraidi.proconnect.common.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.util.List;
import java.util.Map;

@Component
public class GeminiClient implements AiClient{
    private final RestClient client;
    private final ObjectMapper mapper;
    private final String apiKey;


    public GeminiClient(@Value("${gemini.api.key}") String apiKey, ObjectMapper objectMapper){
        this.apiKey = apiKey;
        this.mapper = objectMapper;
        this.client = RestClient.builder()
                .baseUrl("https://generativelanguage.googleapis.com/v1beta/models")
                .build();
    }


    @Override
    public <T> T generateJson(String prompt, Class<T> responseType) {
        String rawJson = generateTextInternal(prompt, true);
        try{
            return mapper.readValue(rawJson, responseType);
        } catch (JacksonException e) {
            throw new ApiException(HttpStatus.INTERNAL_SERVER_ERROR, "Erreur de parsing de la réponse IA: " + e.getMessage());
        }
    }


    @Override
    public String generateText(String prompt) {
        return generateTextInternal(prompt, false);
    }

    private String generateTextInternal(String prompt, boolean forceJson) {
        Map<String, Object> generationConfig = forceJson
                ? Map.of("responseMimeType", "application/json")
                : Map.of();

        Map<String, Object> requestBody = Map.of(
                "contents", List.of(Map.of("parts", List.of(Map.of("text", prompt)))),
                "generationConfig", generationConfig
        );

        try {
            String response = client.post()
                    .uri(uriBuilder -> uriBuilder
                            .path("/gemini-1.5-flash:generateContent")
                            .queryParam("key", apiKey)
                            .build())
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(requestBody)
                    .retrieve()
                    .body(String.class);

            JsonNode root = mapper.readTree(response);

            return root.path("candidates").get(0)
                    .path("content").path("parts").get(0)
                    .path("text").asString();
        }catch (Exception e){
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Erreur de communication avec l'IA: " + e.getMessage());
        }


    }

}
