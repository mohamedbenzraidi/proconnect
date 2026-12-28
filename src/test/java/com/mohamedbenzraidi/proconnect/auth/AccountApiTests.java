package com.mohamedbenzraidi.proconnect.auth;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class AccountApiTests extends ApiTestSupport {

    @Test
    void passwordChangesOnlyWithTheCurrentOne() throws Exception {
        TestUser user = newUser("STUDENT");

        var wrong = call("PUT", "/account/password", user, body("wrong-password", "new-password-1"));
        assertThat(wrong.statusCode()).isEqualTo(400);
        assertThat(login(user, "password1")).isEqualTo(200);

        assertThat(call("PUT", "/account/password", user, body("password1", "new-password-1")).statusCode()).isEqualTo(204);
        assertThat(login(user, "password1")).isEqualTo(401);
        assertThat(login(user, "new-password-1")).isEqualTo(200);
    }

    @Test
    void shortPasswordAndMissingTokenAreRejected() throws Exception {
        var response = call("PUT", "/account/password", newUser("STUDENT"), body("password1", "short"));
        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response).path("fieldErrors").has("newPassword")).isTrue();
        assertThat(call("PUT", "/account/password", null, body("password1", "new-password-1")).statusCode()).isEqualTo(401);
    }

    @Test
    void deletedAccountLeavesNothingBehind() throws Exception {
        TestUser recruiter = newUser("RECRUITER");
        TestUser student = newUser("STUDENT");
        TestUser other = newUser("STUDENT");
        String offer = json(call("POST", "/opportunities", recruiter, VALID_OPPORTUNITY)).path("id").asString();
        call("POST", "/opportunities/" + offer + "/apply", student, null);
        call("POST", "/profile/skills", recruiter, "{\"name\":\"Java\"}");
        call("PUT", "/preferences/me", recruiter, "{\"preferredLocations\":[],\"preferredEmploymentTypes\":[],"
                + "\"preferredWorkArrangements\":[],\"targetRoles\":[],\"areasOfInterest\":[]}");
        call("POST", "/devices/register", recruiter, "{\"token\":\"token-" + recruiter.id() + "\"}");
        call("POST", "/connections/request", student, "{\"receiverId\":\"" + recruiter.id() + "\"}");
        call("POST", "/messages", recruiter, "{\"recipientId\":\"" + student.id() + "\",\"content\":\"Bonjour\"}");
        call("POST", "/messages", other, "{\"recipientId\":\"" + student.id() + "\",\"content\":\"Salut\"}");
        call("GET", "/opportunities", null, null); // remplit le cache de la liste

        assertThat(call("POST", "/account/delete", recruiter, "{\"password\":\"wrong\"}").statusCode()).isEqualTo(400);
        assertThat(call("GET", "/profile/me", recruiter, null).statusCode()).isEqualTo(200);
        assertThat(call("POST", "/account/delete", recruiter, "{\"password\":\"password1\"}").statusCode()).isEqualTo(204);

        assertThat(call("GET", "/profile/me", recruiter, null).statusCode()).isEqualTo(401);
        assertThat(login(recruiter, "password1")).isEqualTo(401);
        assertThat(call("GET", "/profile/" + recruiter.id(), student, null).statusCode()).isEqualTo(404);
        assertThat(call("GET", "/opportunities", null, null).body()).doesNotContain(offer);
        assertThat(json(call("GET", "/opportunities/my-applications", student, null))).isEmpty();
        assertThat(json(call("GET", "/connections", student, null))).isEmpty();
        // Les échanges avec les autres membres restent.
        var conversations = json(call("GET", "/conversations", student, null));
        assertThat(conversations).hasSize(1);
        assertThat(conversations.path(0).path("userId").asString()).isEqualTo(other.id());
    }

    private static String body(String current, String next) {
        return "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next);
    }

    private int login(TestUser user, String password) throws Exception {
        return call("POST", "/auth/login", null, "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(user.email(), password)).statusCode();
    }
}
