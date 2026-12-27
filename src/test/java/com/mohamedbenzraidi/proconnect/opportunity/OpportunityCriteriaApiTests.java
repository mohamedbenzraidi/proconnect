package com.mohamedbenzraidi.proconnect.opportunity;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

import static org.assertj.core.api.Assertions.assertThat;

/** Critères facultatifs d'une offre : modification, lecture par le recruteur et date d'expiration. */
class OpportunityCriteriaApiTests extends ApiTestSupport {

    private static final List<String> CRITERIA = List.of("minExperienceMonths", "requiredEducationLevel",
            "requiredFieldOfStudy", "workArrangement", "preferredSkills", "expiresAt");

    private static final Instant EXPIRES_AT = Instant.now().plus(30, ChronoUnit.DAYS).truncatedTo(ChronoUnit.SECONDS);

    private static final String WITH_CRITERIA = """
            {"title":"Stage Java","organization":"ACME","description":"Backend","location":"Rabat",
             "employmentType":"STAGE","requiredSkills":"Java","minExperienceMonths":6,
             "requiredEducationLevel":"BACHELOR","requiredFieldOfStudy":"  Computer Science ",
             "workArrangement":"HYBRID","preferredSkills":" Docker, SQL ","expiresAt":"%s"}
            """.formatted(EXPIRES_AT);

    @Autowired private OpportunityRepository opportunities;

    @Test
    void updateKeepsAndReturnsTheCriteria() throws Exception {
        TestUser owner = newUser("RECRUITER");
        String id = publish(owner, VALID_OPPORTUNITY);
        call("GET", "/opportunities/" + id, owner, null); // remplit le cache du détail

        var updated = call("PUT", "/opportunities/" + id, owner, WITH_CRITERIA);

        assertThat(updated.statusCode()).isEqualTo(200);
        assertCriteria(json(updated));
        assertCriteria(json(call("GET", "/opportunities/" + id, owner, null)));
    }

    @Test
    void mineReturnsTheCriteria() throws Exception {
        TestUser owner = newUser("RECRUITER");
        publish(owner, WITH_CRITERIA);

        var mine = json(call("GET", "/opportunities/mine", owner, null));

        assertThat(mine).hasSize(1);
        assertCriteria(mine.path(0));
        assertThat(mine.path(0).path("applicationCount").asLong()).isZero();
    }

    @Test
    void criteriaOmittedFromAnUpdateBecomeNull() throws Exception {
        TestUser owner = newUser("RECRUITER");
        String id = publish(owner, WITH_CRITERIA);

        var updated = call("PUT", "/opportunities/" + id, owner, VALID_OPPORTUNITY);

        assertThat(updated.statusCode()).isEqualTo(200);
        assertNoCriteria(json(updated));
        assertNoCriteria(json(call("GET", "/opportunities/" + id, owner, null)));
        assertNoCriteria(json(call("GET", "/opportunities/mine", owner, null)).path(0));
    }

    @Test
    void invalidCriteriaAreRejectedAndLeaveTheOfferUnchanged() throws Exception {
        TestUser owner = newUser("RECRUITER");
        String id = publish(owner, WITH_CRITERIA);

        var negative = call("PUT", "/opportunities/" + id, owner,
                WITH_CRITERIA.replace("\"minExperienceMonths\":6", "\"minExperienceMonths\":-1"));
        assertThat(negative.statusCode()).isEqualTo(400);
        assertThat(json(negative).path("fieldErrors").has("minExperienceMonths")).isTrue();

        var past = call("PUT", "/opportunities/" + id, owner,
                WITH_CRITERIA.replace(EXPIRES_AT.toString(), "2020-01-01T00:00:00Z"));
        assertThat(past.statusCode()).isEqualTo(400);
        assertThat(json(past).path("fieldErrors").has("expiresAt")).isTrue();

        assertThat(call("PUT", "/opportunities/" + id, owner, WITH_CRITERIA.replace("HYBRID", "MOON")).statusCode())
                .isEqualTo(400);
        assertCriteria(json(call("GET", "/opportunities/" + id, owner, null)));
    }

    @Test
    void applyingToAnExpiredOfferReturns409() throws Exception {
        assertCannotApply(offer -> offer.setExpiresAt(Instant.now().minusSeconds(60)));
    }

    @Test
    void applyingToAClosedOfferReturns409() throws Exception {
        assertCannotApply(offer -> offer.setClosedAt(Instant.now()));
    }

    @Test
    void applyingBeforeTheExpirationDateIsAccepted() throws Exception {
        String id = publish(newUser("RECRUITER"), WITH_CRITERIA);

        assertThat(call("POST", "/opportunities/" + id + "/apply", newUser("STUDENT"), null).statusCode())
                .isEqualTo(201);
    }

    /** L'API refuse une date passée : l'offre est donc fermée directement en base. */
    private void assertCannotApply(Consumer<Opportunity> close) throws Exception {
        String id = publish(newUser("RECRUITER"), VALID_OPPORTUNITY);
        Opportunity offer = opportunities.findById(UUID.fromString(id)).orElseThrow();
        close.accept(offer);
        opportunities.save(offer);
        TestUser student = newUser("STUDENT");

        var response = call("POST", "/opportunities/" + id + "/apply", student, null);

        assertThat(response.statusCode()).isEqualTo(409);
        assertThat(json(response).path("message").asString()).isEqualTo("Cette opportunité n'est plus disponible");
        assertThat(json(call("GET", "/opportunities/my-applications", student, null))).isEmpty();
    }

    private static void assertCriteria(JsonNode offer) {
        assertThat(offer.path("minExperienceMonths").asInt()).isEqualTo(6);
        assertThat(offer.path("requiredEducationLevel").asString()).isEqualTo("BACHELOR");
        assertThat(offer.path("requiredFieldOfStudy").asString()).isEqualTo("Computer Science");
        assertThat(offer.path("workArrangement").asString()).isEqualTo("HYBRID");
        assertThat(offer.path("preferredSkills").asString()).isEqualTo("Docker, SQL");
        assertThat(Instant.parse(offer.path("expiresAt").asString())).isEqualTo(EXPIRES_AT);
    }

    private static void assertNoCriteria(JsonNode offer) {
        assertThat(CRITERIA).allSatisfy(field -> {
            assertThat(offer.has(field)).as("présence de %s", field).isTrue();
            assertThat(offer.path(field).isNull()).as("%s nul", field).isTrue();
        });
    }

    private String publish(TestUser recruiter, String body) throws Exception {
        var response = call("POST", "/opportunities", recruiter, body);
        assertThat(response.statusCode()).isEqualTo(201);
        return json(response).path("id").asString();
    }
}
