package com.mohamedbenzraidi.proconnect.opportunity;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class OpportunityManagementApiTests extends ApiTestSupport {

    private static final String UPDATED_OPPORTUNITY = """
            {"title":"Stage Kotlin","organization":"ACME","description":"Android","location":"Tanger","employmentType":"STAGE","requiredSkills":"Kotlin"}
            """;

    @Test
    void detailReturnsOpportunityWithRecruiter() throws Exception {
        TestUser recruiter = newUser("RECRUITER");
        String id = publish(recruiter);

        var response = call("GET", "/opportunities/" + id, newUser("STUDENT"), null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).path("title").asString()).isEqualTo("Stage Java");
        assertThat(json(response).path("recruiterId").asString()).isEqualTo(recruiter.id());
    }

    @Test
    void unknownOpportunityReturns404() throws Exception {
        assertThat(call("GET", "/opportunities/" + UUID.randomUUID(), newUser("STUDENT"), null).statusCode())
                .isEqualTo(404);
    }

    @Test
    void mineListsOnlyOwnOpportunitiesWithApplicationCounts() throws Exception {
        TestUser owner = newUser("RECRUITER");
        String id = publish(owner);
        publish(newUser("RECRUITER"));
        String applicationId = apply(newUser("STUDENT"), id);
        apply(newUser("STUDENT"), id);
        call("PATCH", "/opportunities/applications/" + applicationId + "/status", owner, "{\"status\":\"ACCEPTED\"}");

        var mine = json(call("GET", "/opportunities/mine", owner, null));

        assertThat(mine).hasSize(1);
        assertThat(mine.path(0).path("id").asString()).isEqualTo(id);
        assertThat(mine.path(0).path("applicationCount").asLong()).isEqualTo(2);
        assertThat(mine.path(0).path("pendingCount").asLong()).isEqualTo(1);
    }

    @Test
    void onlyOwnerUpdatesAndListingShowsTheChange() throws Exception {
        TestUser owner = newUser("RECRUITER");
        String id = publish(owner);
        call("GET", "/opportunities", null, null); // remplit le cache de la liste
        call("GET", "/opportunities/" + id, owner, null); // et celui du détail

        assertThat(call("PUT", "/opportunities/" + id, newUser("RECRUITER"), UPDATED_OPPORTUNITY).statusCode())
                .isEqualTo(403);

        var updated = call("PUT", "/opportunities/" + id, owner, UPDATED_OPPORTUNITY);
        assertThat(updated.statusCode()).isEqualTo(200);
        assertThat(json(updated).path("title").asString()).isEqualTo("Stage Kotlin");

        assertThat(json(call("GET", "/opportunities/" + id, owner, null)).path("location").asString())
                .isEqualTo("Tanger");
        var listed = json(call("GET", "/opportunities", null, null)).valueStream()
                .filter(o -> o.path("id").asString().equals(id)).findFirst().orElseThrow();
        assertThat(listed.path("title").asString()).isEqualTo("Stage Kotlin");
    }

    @Test
    void updateWithBlankTitleReturns400WithFieldErrors() throws Exception {
        TestUser owner = newUser("RECRUITER");
        String id = publish(owner);

        var response = call("PUT", "/opportunities/" + id, owner, UPDATED_OPPORTUNITY.replace("Stage Kotlin", " "));

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response).path("fieldErrors").has("title")).isTrue();
    }

    @Test
    void onlyOwnerDeletesAndApplicationsGoWithIt() throws Exception {
        TestUser owner = newUser("RECRUITER");
        String id = publish(owner);
        TestUser student = newUser("STUDENT");
        apply(student, id);
        call("GET", "/opportunities", null, null);

        assertThat(call("DELETE", "/opportunities/" + id, newUser("RECRUITER"), null).statusCode()).isEqualTo(403);
        assertThat(call("DELETE", "/opportunities/" + id, student, null).statusCode()).isEqualTo(403);

        assertThat(call("DELETE", "/opportunities/" + id, owner, null).statusCode()).isEqualTo(204);
        assertThat(call("GET", "/opportunities/" + id, owner, null).statusCode()).isEqualTo(404);
        assertThat(json(call("GET", "/opportunities", null, null)).findValuesAsString("id")).doesNotContain(id);
        assertThat(json(call("GET", "/opportunities/my-applications", student, null))).isEmpty();
    }

    @Test
    void anyMemberCanReadAnotherProfile() throws Exception {
        TestUser student = newUser("STUDENT");
        call("POST", "/profile/skills", student, "{\"name\":\"Kotlin\"}");

        var response = call("GET", "/profile/" + student.id(), newUser("RECRUITER"), null);

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).path("userId").asString()).isEqualTo(student.id());
        assertThat(json(response).path("skills").path(0).path("name").asString()).isEqualTo("Kotlin");
        assertThat(call("GET", "/profile/" + UUID.randomUUID(), student, null).statusCode()).isEqualTo(404);
        assertThat(call("GET", "/profile/" + student.id(), null, null).statusCode()).isEqualTo(401);
    }

    private String publish(TestUser recruiter) throws Exception {
        var response = call("POST", "/opportunities", recruiter, VALID_OPPORTUNITY);
        assertThat(response.statusCode()).isEqualTo(201);
        return json(response).path("id").asString();
    }

    private String apply(TestUser applicant, String opportunityId) throws Exception {
        var response = call("POST", "/opportunities/" + opportunityId + "/apply", applicant, null);
        assertThat(response.statusCode()).isEqualTo(201);
        return json(response).path("id").asString();
    }
}
