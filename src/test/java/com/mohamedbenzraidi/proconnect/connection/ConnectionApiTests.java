package com.mohamedbenzraidi.proconnect.connection;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;

import static org.assertj.core.api.Assertions.assertThat;

class ConnectionApiTests extends ApiTestSupport {

    @Test
    void onlyReceiverCanAcceptRequest() throws Exception {
        TestUser sender = newUser("STUDENT");
        TestUser receiver = newUser("STUDENT");
        TestUser stranger = newUser("STUDENT");
        String connectionId = request(sender, receiver);

        assertThat(call("POST", "/connections/" + connectionId + "/accept", sender, null).statusCode()).isEqualTo(403);
        assertThat(call("POST", "/connections/" + connectionId + "/accept", stranger, null).statusCode()).isEqualTo(403);

        var accepted = call("POST", "/connections/" + connectionId + "/accept", receiver, null);
        assertThat(accepted.statusCode()).isEqualTo(200);
        assertThat(json(accepted).path("status").asString()).isEqualTo("ACCEPTED");
    }

    @Test
    void acceptingTwiceReturns409() throws Exception {
        TestUser sender = newUser("STUDENT");
        TestUser receiver = newUser("STUDENT");
        String connectionId = request(sender, receiver);
        assertThat(call("POST", "/connections/" + connectionId + "/accept", receiver, null).statusCode()).isEqualTo(200);

        var again = call("POST", "/connections/" + connectionId + "/accept", receiver, null);

        assertThat(again.statusCode()).isEqualTo(409);
        assertThat(json(again).path("message").asString()).isNotBlank();
    }

    @Test
    void reverseRequestAfterExistingOneReturns409() throws Exception {
        TestUser sender = newUser("STUDENT");
        TestUser receiver = newUser("STUDENT");
        request(sender, receiver);

        var reverse = call("POST", "/connections/request", receiver, "{\"receiverId\":\"" + sender.id() + "\"}");

        assertThat(reverse.statusCode()).isEqualTo(409);
    }

    @Test
    void thirdPartyCannotDeleteConnection() throws Exception {
        TestUser sender = newUser("STUDENT");
        TestUser receiver = newUser("STUDENT");
        String connectionId = request(sender, receiver);

        assertThat(call("DELETE", "/connections/" + connectionId, newUser("STUDENT"), null).statusCode())
                .isEqualTo(403);
        assertThat(json(call("GET", "/connections", sender, null))).hasSize(1);
    }

    @Test
    void eitherParticipantCanDeleteConnection() throws Exception {
        TestUser sender = newUser("STUDENT");
        TestUser receiver = newUser("STUDENT");
        String connectionId = request(sender, receiver);

        assertThat(call("DELETE", "/connections/" + connectionId, receiver, null).statusCode()).isEqualTo(204);

        assertThat(json(call("GET", "/connections", sender, null))).isEmpty();
        assertThat(call("POST", "/connections/request", sender, "{\"receiverId\":\"" + receiver.id() + "\"}")
                .statusCode()).isEqualTo(201);
    }

    @Test
    void searchReturnsConnectionStatusForBothSides() throws Exception {
        TestUser sender = newUser("STUDENT");
        TestUser receiver = newUser("RECRUITER");
        TestUser unrelated = newUser("STUDENT");
        String connectionId = request(sender, receiver);

        assertThat(searchHit(sender, receiver).path("connectionStatus").asString()).isEqualTo("PENDING");
        assertThat(searchHit(receiver, sender).path("connectionStatus").asString()).isEqualTo("PENDING");
        assertThat(searchHit(sender, unrelated).path("connectionStatus").isNull()).isTrue();

        call("POST", "/connections/" + connectionId + "/accept", receiver, null);

        JsonNode hit = searchHit(sender, receiver);
        assertThat(hit.path("connectionStatus").asString()).isEqualTo("ACCEPTED");
        assertThat(hit.path("role").asString()).isEqualTo("RECRUITER");
        assertThat(searchHit(receiver, sender).path("connectionStatus").asString()).isEqualTo("ACCEPTED");
    }

    @Test
    void searchExcludesCurrentUser() throws Exception {
        TestUser user = newUser("STUDENT");

        var response = call("GET", "/users/search?query=" + encode(user.email()), user, null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response)).isEmpty();
    }

    private String request(TestUser sender, TestUser receiver) throws Exception {
        var response = call("POST", "/connections/request", sender, "{\"receiverId\":\"" + receiver.id() + "\"}");
        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(json(response).path("status").asString()).isEqualTo("PENDING");
        return json(response).path("id").asString();
    }

    /** Recherche l'utilisateur {@code target} par son email (unique) et renvoie l'unique résultat. */
    private JsonNode searchHit(TestUser searcher, TestUser target) throws Exception {
        var response = call("GET", "/users/search?query=" + encode(target.email()), searcher, null);
        assertThat(response.statusCode()).isEqualTo(200);
        JsonNode results = json(response);
        assertThat(results).hasSize(1);
        assertThat(results.path(0).path("id").asString()).isEqualTo(target.id());
        return results.path(0);
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
