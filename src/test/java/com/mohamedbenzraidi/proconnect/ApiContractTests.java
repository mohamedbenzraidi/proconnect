package com.mohamedbenzraidi.proconnect;

import com.mohamedbenzraidi.proconnect.ai.AiClient;
import com.mohamedbenzraidi.proconnect.ai.dto.ProfileAnalysisResponse;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.core.env.Environment;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * Passe par un vrai serveur HTTP : MockMvc n'exécute pas le dispatch vers /error,
 * où les erreurs étaient transformées en 401.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class ApiContractTests {

    private static final String VALID_OPPORTUNITY = """
            {"title":"Stage Java","organization":"ACME","description":"Backend","location":"Rabat","employmentType":"STAGE"}
            """;

    @MockitoBean AiClient aiClient;

    @Autowired Environment environment;
    @Autowired ObjectMapper mapper;

    private final HttpClient http = HttpClient.newHttpClient();

    @Test
    void unknownConnectionReceiverReturns404() throws Exception {
        var response = call("POST", "/connections/request", register("STUDENT"),
                "{\"receiverId\":\"" + UUID.randomUUID() + "\"}");

        assertThat(response.statusCode()).isEqualTo(404);
        assertThat(json(response).path("message").asString()).isEqualTo("Destinataire introuvable");
    }

    @Test
    void missingConnectionReceiverReturns400() throws Exception {
        var response = call("POST", "/connections/request", register("STUDENT"), "{}");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response).path("fieldErrors").has("receiverId")).isTrue();
    }

    @Test
    void connectionRequestToSelfReturns400() throws Exception {
        String token = register("STUDENT");
        String ownId = json(call("GET", "/profile/me", token, null)).path("userId").asString();

        var response = call("POST", "/connections/request", token, "{\"receiverId\":\"" + ownId + "\"}");

        assertThat(response.statusCode()).isEqualTo(400);
    }

    @Test
    void duplicateConnectionRequestReturns409() throws Exception {
        String token = register("STUDENT");
        String otherId = json(call("GET", "/profile/me", register("STUDENT"), null)).path("userId").asString();
        String body = "{\"receiverId\":\"" + otherId + "\"}";

        assertThat(call("POST", "/connections/request", token, body).statusCode()).isEqualTo(201);
        assertThat(call("POST", "/connections/request", token, body).statusCode()).isEqualTo(409);
    }

    @Test
    void acceptingUnknownConnectionReturns404() throws Exception {
        var response = call("POST", "/connections/" + UUID.randomUUID() + "/accept", register("STUDENT"), null);

        assertThat(response.statusCode()).isEqualTo(404);
    }

    @Test
    void malformedJsonReturns400() throws Exception {
        assertThat(call("POST", "/ai/chat", register("STUDENT"), "{oops").statusCode()).isEqualTo(400);
    }

    @Test
    void incompleteOpportunityReturns400WithFieldErrors() throws Exception {
        var response = call("POST", "/opportunities", register("RECRUITER"), "{\"title\":\"Stage\"}");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response).path("fieldErrors").has("organization")).isTrue();
    }

    @Test
    void aiRateLimitReturns429() throws Exception {
        when(aiClient.generateText(any())).thenReturn("ok");
        String token = register("STUDENT");
        for (int i = 0; i < 10; i++) {
            assertThat(call("POST", "/ai/chat", token, "{\"message\":\"hi\"}").statusCode()).isEqualTo(200);
        }

        var response = call("POST", "/ai/chat", token, "{\"message\":\"hi\"}");

        assertThat(response.statusCode()).isEqualTo(429);
        assertThat(json(response).path("message").asString()).isNotBlank();
    }

    @Test
    void firstProfileReadPersistsTheProfile() throws Exception {
        when(aiClient.generateJson(any(), eq(ProfileAnalysisResponse.class)))
                .thenReturn(new ProfileAnalysisResponse(50, List.of(), List.of(), "", List.of()));
        String token = register("STUDENT");
        call("GET", "/profile/me", token, null);

        assertThat(call("POST", "/ai/analyze-profile", token, null).statusCode()).isEqualTo(200);
    }

    @Test
    void profileAnalysisKeepsStrengths() {
        var analysis = mapper.readValue("""
                {"profileScore":80,"strengths":["Java"],"improvements":[],"suggestedHeadline":"Dev","missingSkills":[]}
                """, ProfileAnalysisResponse.class);

        assertThat(mapper.valueToTree(analysis).path("strengths").path(0).asString("")).isEqualTo("Java");
    }

    @Test
    void publicRegistrationAsAdminIsForbidden() throws Exception {
        assertThat(registerResponse("ADMIN").statusCode()).isEqualTo(403);
    }

    @Test
    void studentCannotPublishOpportunity() throws Exception {
        assertThat(call("POST", "/opportunities", register("STUDENT"), VALID_OPPORTUNITY).statusCode()).isEqualTo(403);
    }

    @Test
    void recruiterPublishesOpportunityVisibleWithoutToken() throws Exception {
        var created = call("POST", "/opportunities", register("RECRUITER"), VALID_OPPORTUNITY);
        assertThat(created.statusCode()).isEqualTo(201);

        var listing = call("GET", "/opportunities", null, null);
        assertThat(listing.statusCode()).isEqualTo(200);
        assertThat(listing.body()).contains(json(created).path("id").asString());
    }

    @Test
    void privateApplicationRoutesRequireToken() throws Exception {
        assertThat(call("GET", "/opportunities/my-applications", null, null).statusCode()).isEqualTo(401);
        assertThat(call("GET", "/opportunities/" + UUID.randomUUID() + "/applications", null, null).statusCode())
                .isEqualTo(401);
    }

    private String register(String role) throws Exception {
        var response = registerResponse(role);
        assertThat(response.statusCode()).isEqualTo(201);
        return json(response).path("token").asString();
    }

    private HttpResponse<String> registerResponse(String role) throws Exception {
        return call("POST", "/auth/register", null, """
                {"firstName":"Test","lastName":"User","email":"%s@example.com","role":"%s","password":"password1"}
                """.formatted(UUID.randomUUID(), role));
    }

    private JsonNode json(HttpResponse<String> response) {
        return mapper.readTree(response.body());
    }

    private HttpResponse<String> call(String method, String path, String token, String body) throws Exception {
        var request = HttpRequest.newBuilder(URI.create(
                        "http://localhost:" + environment.getProperty("local.server.port") + "/api/v1" + path))
                .header("Content-Type", "application/json")
                .method(method, body == null
                        ? HttpRequest.BodyPublishers.noBody()
                        : HttpRequest.BodyPublishers.ofString(body));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        return http.send(request.build(), HttpResponse.BodyHandlers.ofString());
    }
}
