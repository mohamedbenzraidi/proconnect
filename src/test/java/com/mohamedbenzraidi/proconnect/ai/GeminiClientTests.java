package com.mohamedbenzraidi.proconnect.ai;

import com.mohamedbenzraidi.proconnect.ai.dto.JobMatchResponse;
import com.mohamedbenzraidi.proconnect.ai.dto.ProfileAnalysisResponse;
import com.mohamedbenzraidi.proconnect.ai.exception.AiTemporaryException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicReference;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeminiClientTests {

    private final JsonMapper mapper = JsonMapper.builder().build();
    private final AtomicReference<String> requestBody = new AtomicReference<>();
    private HttpServer server;

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void readTimeoutWhileReceivingBodyIsTemporary() throws Exception {
        // Gemini envoie les en-têtes puis tarde à envoyer le corps : cas vu en conditions réelles
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, 100);
            exchange.getResponseBody().write('{');
            exchange.getResponseBody().flush();
            try {
                Thread.sleep(2_000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        server.start();
        GeminiClient client = new GeminiClient("key", "model", JsonMapper.builder().build(),
                "http://localhost:" + server.getAddress().getPort(), Duration.ofMillis(300));

        assertThatThrownBy(() -> client.generateText("hello")).isInstanceOf(AiTemporaryException.class);
    }

    @Test
    void profileAnalysisIsRequestedWithItsSchema() throws Exception {
        GeminiClient client = answering("""
                {"profileScore":70,"strengths":["Java"],"improvements":[],"suggestedHeadline":"Dev","missingSkills":[]}""");

        ProfileAnalysisResponse analysis = client.generateJson("Analyse", ProfileAnalysisResponse.class);

        assertThat(analysis).isEqualTo(new ProfileAnalysisResponse(70, List.of("Java"), List.of(), "Dev", List.of()));
        assertThat(request().at("/contents/0/parts/0/text").asString()).isEqualTo("Analyse");
        assertSchema("""
                {"type":"OBJECT",
                 "properties":{
                   "profileScore":{"type":"INTEGER"},
                   "strengths":{"type":"ARRAY","items":{"type":"STRING"}},
                   "improvements":{"type":"ARRAY","items":{"type":"STRING"}},
                   "suggestedHeadline":{"type":"STRING"},
                   "missingSkills":{"type":"ARRAY","items":{"type":"STRING"}}},
                 "required":["profileScore","strengths","improvements","suggestedHeadline","missingSkills"]}""");
    }

    @Test
    void jobMatchIsRequestedWithItsSchema() throws Exception {
        GeminiClient client = answering("""
                {"matchPercentage":62.5,"summary":"S","matchingSkills":[],"missingSkills":["SQL"],"recommendation":"R"}""");

        JobMatchResponse match = client.generateJson("Compare", JobMatchResponse.class);

        assertThat(match).isEqualTo(new JobMatchResponse(62.5, "S", List.of(), List.of("SQL"), "R"));
        assertSchema("""
                {"type":"OBJECT",
                 "properties":{
                   "matchPercentage":{"type":"NUMBER"},
                   "summary":{"type":"STRING"},
                   "matchingSkills":{"type":"ARRAY","items":{"type":"STRING"}},
                   "missingSkills":{"type":"ARRAY","items":{"type":"STRING"}},
                   "recommendation":{"type":"STRING"}},
                 "required":["matchPercentage","summary","matchingSkills","missingSkills","recommendation"]}""");
    }

    @Test
    void plainTextIsRequestedWithoutSchema() throws Exception {
        GeminiClient client = answering("Bonjour");

        assertThat(client.generateText("Salut")).isEqualTo("Bonjour");

        assertThat(request().at("/contents/0/parts/0/text").asString()).isEqualTo("Salut");
        assertThat(request().path("generationConfig").has("responseSchema")).isFalse();
        assertThat(request().path("generationConfig").has("responseMimeType")).isFalse();
    }

    private void assertSchema(String expected) {
        assertThat(request().at("/generationConfig/responseMimeType").asString()).isEqualTo("application/json");
        assertThat(request().at("/generationConfig/responseSchema")).isEqualTo(mapper.readTree(expected));
    }

    private JsonNode request() {
        return mapper.readTree(requestBody.get());
    }

    /** Faux Gemini qui garde la requête et répond toujours ce texte. */
    private GeminiClient answering(String text) throws Exception {
        byte[] response = mapper.writeValueAsBytes(Map.of("candidates",
                List.of(Map.of("content", Map.of("parts", List.of(Map.of("text", text)))))));
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            requestBody.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, response.length);
            exchange.getResponseBody().write(response);
            exchange.close();
        });
        server.start();
        return new GeminiClient("key", "model", mapper,
                "http://localhost:" + server.getAddress().getPort(), Duration.ofSeconds(5));
    }
}
