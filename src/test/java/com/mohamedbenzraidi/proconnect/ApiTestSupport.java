package com.mohamedbenzraidi.proconnect;

import com.mohamedbenzraidi.proconnect.ai.AiClient;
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
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Base des tests d'API : vrai serveur HTTP (comme {@link ApiContractTests}),
 * car MockMvc n'exécute pas le dispatch d'erreur vers /error.
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
public abstract class ApiTestSupport {

    protected static final String VALID_OPPORTUNITY = """
            {"title":"Stage Java","organization":"ACME","description":"Backend","location":"Rabat","employmentType":"STAGE"}
            """;

    @MockitoBean protected AiClient aiClient;

    @Autowired protected Environment environment;
    @Autowired protected ObjectMapper mapper;

    private final HttpClient http = HttpClient.newHttpClient();

    /** Utilisateur inscrit : jeton, identifiant et email. */
    protected record TestUser(String token, String id, String email) {}

    protected TestUser newUser(String role) throws Exception {
        return newUser("Test", "User", role);
    }

    protected TestUser newUser(String firstName, String lastName, String role) throws Exception {
        String email = UUID.randomUUID() + "@example.com";
        var response = call("POST", "/auth/register", null, """
                {"firstName":"%s","lastName":"%s","email":"%s","role":"%s","password":"password1"}
                """.formatted(firstName, lastName, email, role));
        assertThat(response.statusCode()).isEqualTo(201);
        JsonNode body = json(response);
        return new TestUser(body.path("token").asString(), body.path("userId").asString(), email);
    }

    protected int port() {
        return Integer.parseInt(environment.getProperty("local.server.port"));
    }

    protected JsonNode json(HttpResponse<String> response) {
        return mapper.readTree(response.body());
    }

    protected HttpResponse<String> call(String method, String path, TestUser user, String body) throws Exception {
        String token = user == null ? null : user.token();
        var request = HttpRequest.newBuilder(URI.create("http://localhost:" + port() + "/api/v1" + path))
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
