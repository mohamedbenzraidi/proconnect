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

    private static String body(String current, String next) {
        return "{\"currentPassword\":\"%s\",\"newPassword\":\"%s\"}".formatted(current, next);
    }

    private int login(TestUser user, String password) throws Exception {
        return call("POST", "/auth/login", null, "{\"email\":\"%s\",\"password\":\"%s\"}".formatted(user.email(), password)).statusCode();
    }
}
