package com.mohamedbenzraidi.proconnect.recommendation.event;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingTarget;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.transaction.event.TransactionalEventListener;
import tools.jackson.databind.JsonNode;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.CopyOnWriteArrayList;

import static org.assertj.core.api.Assertions.assertThat;

/** Chaque modification validée d'une offre ou d'un profil demande le recalcul de ses recommandations. */
class EmbeddingRefreshEventTests extends ApiTestSupport {

    private static final String EXPERIENCE =
            "{\"company\":\"ACME\",\"position\":\"Dev\",\"startDate\":\"2024-01\",\"endDate\":\"2024-06\"}";
    private static final String EDUCATION =
            "{\"institution\":\"ENSA\",\"degree\":\"Master\",\"startDate\":\"2022-09\",\"endDate\":\"2024-06\"}";

    /** Écoute après validation, comme le vrai listener : un événement annulé n'est pas compté. */
    static class Recorder {
        final List<EmbeddingRefreshEvent> events = new CopyOnWriteArrayList<>();

        @TransactionalEventListener
        public void record(EmbeddingRefreshEvent event) {
            events.add(event);
        }
    }

    @TestConfiguration(proxyBeanMethods = false)
    static class RecorderConfig {
        @Bean
        Recorder recorder() {
            return new Recorder();
        }
    }

    @Autowired private Recorder recorder;

    @BeforeEach
    void clear() {
        recorder.events.clear();
    }

    @Test
    void editingAnOfferPublishesARefresh() throws Exception {
        TestUser owner = newUser("RECRUITER");
        String id = json(call("POST", "/opportunities", owner, VALID_OPPORTUNITY)).path("id").asString();
        assertThat(recorder.events).containsExactly(offerEvent(id));
        recorder.events.clear();

        assertThat(call("PUT", "/opportunities/" + id, owner, VALID_OPPORTUNITY).statusCode()).isEqualTo(200);

        assertThat(recorder.events).containsExactly(offerEvent(id));
    }

    @Test
    void refusedOfferEditPublishesNothing() throws Exception {
        String id = json(call("POST", "/opportunities", newUser("RECRUITER"), VALID_OPPORTUNITY)).path("id").asString();
        TestUser other = newUser("RECRUITER");
        recorder.events.clear();

        assertThat(call("PUT", "/opportunities/" + id, other, VALID_OPPORTUNITY).statusCode()).isEqualTo(403);

        assertThat(recorder.events).isEmpty();
    }

    @Test
    void removingASkillPublishesARefresh() throws Exception {
        TestUser student = newUser("STUDENT");
        JsonNode profile = change("POST", "/profile/skills", student, "{\"name\":\"Java\"}");

        assertRefreshed(profile, "DELETE", "/profile/skills/" + firstId(profile, "skills"), student, null);
    }

    @Test
    void editingAndRemovingAnExperiencePublishRefreshes() throws Exception {
        TestUser student = newUser("STUDENT");
        JsonNode profile = change("POST", "/profile/experiences", student, EXPERIENCE);
        String path = "/profile/experiences/" + firstId(profile, "experiences");

        assertRefreshed(profile, "PUT", path, student, EXPERIENCE.replace("Dev", "Lead"));
        assertRefreshed(profile, "DELETE", path, student, null);
    }

    @Test
    void editingAndRemovingAnEducationPublishRefreshes() throws Exception {
        TestUser student = newUser("STUDENT");
        JsonNode profile = change("POST", "/profile/education", student, EDUCATION);
        String path = "/profile/education/" + firstId(profile, "education");

        assertRefreshed(profile, "PUT", path, student, EDUCATION.replace("Master", "Doctorat"));
        assertRefreshed(profile, "DELETE", path, student, null);
    }

    @Test
    void unknownProfileItemsPublishNothing() throws Exception {
        TestUser student = newUser("STUDENT");
        change("POST", "/profile/skills", student, "{\"name\":\"Java\"}");
        recorder.events.clear();

        String unknown = UUID.randomUUID().toString();
        assertThat(call("DELETE", "/profile/skills/" + unknown, student, null).statusCode()).isEqualTo(404);
        assertThat(call("PUT", "/profile/experiences/" + unknown, student, EXPERIENCE).statusCode()).isEqualTo(404);
        assertThat(call("DELETE", "/profile/education/" + unknown, student, null).statusCode()).isEqualTo(404);

        assertThat(recorder.events).isEmpty();
    }

    @Test
    void savingPreferencesRefreshesAnExistingProfile() throws Exception {
        TestUser student = newUser("STUDENT");
        JsonNode profile = json(call("GET", "/profile/me", student, null));

        assertRefreshed(profile, "PUT", "/preferences/me", student, """
                {"preferredLocations":[],"preferredEmploymentTypes":[],"preferredWorkArrangements":[],
                 "targetRoles":["Backend"],"areasOfInterest":[]}
                """);
    }

    private void assertRefreshed(JsonNode profile, String method, String path, TestUser user, String body)
            throws Exception {
        recorder.events.clear();
        change(method, path, user, body);
        assertThat(recorder.events).as("%s %s", method, path).containsExactly(
                new EmbeddingRefreshEvent(EmbeddingTarget.PROFILE, UUID.fromString(profile.path("id").asString())));
    }

    private JsonNode change(String method, String path, TestUser user, String body) throws Exception {
        var response = call(method, path, user, body);
        assertThat(response.statusCode()).as("%s %s", method, path).isEqualTo(200);
        return json(response);
    }

    private static String firstId(JsonNode profile, String list) {
        return profile.path(list).path(0).path("id").asString();
    }

    private static EmbeddingRefreshEvent offerEvent(String id) {
        return new EmbeddingRefreshEvent(EmbeddingTarget.OPPORTUNITY, UUID.fromString(id));
    }
}
