package com.mohamedbenzraidi.proconnect.common.cache;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import static org.assertj.core.api.Assertions.assertThat;

/** Chaque lecture est faite avant l'écriture pour remplir le cache : l'écriture doit l'invalider. */
class CacheEvictionTests extends ApiTestSupport {

    @Test
    void createdOpportunityIsListedImmediately() throws Exception {
        assertThat(call("GET", "/opportunities", null, null).statusCode()).isEqualTo(200);

        var created = call("POST", "/opportunities", newUser("RECRUITER"), VALID_OPPORTUNITY);
        assertThat(created.statusCode()).isEqualTo(201);

        assertThat(call("GET", "/opportunities", null, null).body()).contains(json(created).path("id").asString());
    }

    @Test
    void profileUpdateIsVisibleImmediately() throws Exception {
        TestUser user = newUser("STUDENT");
        assertThat(json(call("GET", "/profile/me", user, null)).path("headline").isNull()).isTrue();

        var updated = call("PUT", "/profile/me", user, """
                {"headline":"Développeur Java","bio":"Bio","location":"Rabat"}
                """);
        assertThat(updated.statusCode()).isEqualTo(200);

        JsonNode profile = json(call("GET", "/profile/me", user, null));
        assertThat(profile.path("headline").asString()).isEqualTo("Développeur Java");
        assertThat(profile.path("location").asString()).isEqualTo("Rabat");
    }

    @Test
    void addedSkillIsVisibleImmediately() throws Exception {
        TestUser user = newUser("STUDENT");
        assertThat(json(call("GET", "/profile/me", user, null)).path("skills")).isEmpty();

        assertThat(call("POST", "/profile/skills", user, "{\"name\":\"Kotlin\"}").statusCode()).isEqualTo(200);

        JsonNode skills = json(call("GET", "/profile/me", user, null)).path("skills");
        assertThat(skills).hasSize(1);
        assertThat(skills.path(0).path("name").asString()).isEqualTo("Kotlin");
    }
}
