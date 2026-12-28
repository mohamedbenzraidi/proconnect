package com.mohamedbenzraidi.proconnect.opportunity;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/** Le nom du recruteur accompagne l'offre partout où elle est affichée. */
class RecruiterNameApiTests extends ApiTestSupport {

    private static final String NAME = "Yasmine El Idrissi";

    private final String skill = "skill" + UUID.randomUUID();
    private TestUser recruiter;
    private TestUser student;
    private String id;

    @BeforeEach
    void prepare() throws Exception {
        recruiter = newUser("Yasmine", "El Idrissi", "RECRUITER");
        student = newUser("STUDENT");
        call("POST", "/profile/skills", student, "{\"name\":\"" + skill + "\"}");
        id = publish();
    }

    @Test
    void offerRoutesNameTheRecruiter() throws Exception {
        assertNamed(find(json(call("GET", "/opportunities", null, null)), ""));
        assertNamed(find(json(call("GET", "/opportunities", null, null)), "")); // depuis le cache
        assertNamed(json(call("GET", "/opportunities/" + id, student, null)));
        assertNamed(find(json(call("GET", "/opportunities/mine", recruiter, null)), ""));
        assertNamed(json(call("PUT", "/opportunities/" + id, recruiter, offer())));
    }

    @Test
    void recommendationRoutesNameTheRecruiter() throws Exception {
        String source = publish();

        JsonNode feed = json(call("GET", "/recommendations/opportunities", student, null)).path("items");
        JsonNode similar = json(call("GET", "/recommendations/opportunities/" + source + "/similar", student, null));

        assertNamed(find(feed, "opportunity").path("opportunity"));
        assertNamed(find(similar, "opportunity").path("opportunity"));
        assertNamed(json(call("GET", "/recommendations/opportunities/" + id + "/match", student, null)).path("opportunity"));
    }

    private void assertNamed(JsonNode offer) {
        assertThat(offer.path("id").asString()).isEqualTo(id);
        assertThat(offer.path("recruiterName").asString()).isEqualTo(NAME);
        assertThat(offer.path("recruiterId").asString()).isEqualTo(recruiter.id());
    }

    /** L'offre du test dans une liste, directement ou sous le champ {@code wrapper}. */
    private JsonNode find(JsonNode list, String wrapper) {
        return list.valueStream()
                .filter(item -> (wrapper.isEmpty() ? item : item.path(wrapper)).path("id").asString().equals(id))
                .findFirst().orElseThrow();
    }

    private String publish() throws Exception {
        var response = call("POST", "/opportunities", recruiter, offer());
        assertThat(response.statusCode()).isEqualTo(201);
        assertThat(json(response).path("recruiterName").asString()).isEqualTo(NAME);
        return json(response).path("id").asString();
    }

    private String offer() {
        return """
                {"title":"Stage","organization":"ACME","description":"d","location":"Rabat","employmentType":"STAGE","requiredSkills":"%s"}
                """.formatted(skill);
    }
}
