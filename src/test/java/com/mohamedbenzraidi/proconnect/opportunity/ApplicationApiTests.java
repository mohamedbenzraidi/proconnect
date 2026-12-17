package com.mohamedbenzraidi.proconnect.opportunity;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import org.junit.jupiter.api.Test;

import static org.assertj.core.api.Assertions.assertThat;

class ApplicationApiTests extends ApiTestSupport {

    @Test
    void applyingTwiceReturns409() throws Exception {
        String opportunityId = publish(newUser("RECRUITER"));
        TestUser student = newUser("STUDENT");

        assertThat(call("POST", "/opportunities/" + opportunityId + "/apply", student, null).statusCode())
                .isEqualTo(201);
        assertThat(call("POST", "/opportunities/" + opportunityId + "/apply", student, null).statusCode())
                .isEqualTo(409);
        assertThat(json(call("GET", "/opportunities/my-applications", student, null))).hasSize(1);
    }

    @Test
    void applyingToOwnOpportunityReturns400() throws Exception {
        TestUser recruiter = newUser("RECRUITER");
        String opportunityId = publish(recruiter);

        assertThat(call("POST", "/opportunities/" + opportunityId + "/apply", recruiter, null).statusCode())
                .isEqualTo(400);
    }

    @Test
    void onlyOwnerSeesApplicants() throws Exception {
        TestUser owner = newUser("RECRUITER");
        String opportunityId = publish(owner);
        TestUser student = newUser("STUDENT");
        apply(student, opportunityId);

        assertThat(call("GET", "/opportunities/" + opportunityId + "/applications", newUser("RECRUITER"), null)
                .statusCode()).isEqualTo(403);
        assertThat(call("GET", "/opportunities/" + opportunityId + "/applications", student, null).statusCode())
                .isEqualTo(403);

        var applicants = call("GET", "/opportunities/" + opportunityId + "/applications", owner, null);
        assertThat(applicants.statusCode()).isEqualTo(200);
        assertThat(json(applicants)).hasSize(1);
        assertThat(json(applicants).path(0).path("applicantId").asString()).isEqualTo(student.id());
    }

    @Test
    void onlyOwnerChangesStatus() throws Exception {
        TestUser owner = newUser("RECRUITER");
        TestUser student = newUser("STUDENT");
        String applicationId = apply(student, publish(owner));

        assertThat(setStatus(newUser("RECRUITER"), applicationId, "ACCEPTED").statusCode()).isEqualTo(403);
        assertThat(setStatus(student, applicationId, "ACCEPTED").statusCode()).isEqualTo(403);

        var accepted = setStatus(owner, applicationId, "ACCEPTED");
        assertThat(accepted.statusCode()).isEqualTo(200);
        assertThat(json(accepted).path("status").asString()).isEqualTo("ACCEPTED");
        assertThat(json(call("GET", "/opportunities/my-applications", student, null)).path(0).path("status")
                .asString()).isEqualTo("ACCEPTED");
    }

    @Test
    void finalDecisionCannotBeReversed() throws Exception {
        TestUser owner = newUser("RECRUITER");
        String applicationId = apply(newUser("STUDENT"), publish(owner));
        assertThat(setStatus(owner, applicationId, "REJECTED").statusCode()).isEqualTo(200);

        assertThat(setStatus(owner, applicationId, "REJECTED").statusCode()).isEqualTo(200);
        assertThat(setStatus(owner, applicationId, "ACCEPTED").statusCode()).isEqualTo(409);
    }

    @Test
    void pendingIsNotAValidDecision() throws Exception {
        TestUser owner = newUser("RECRUITER");
        String applicationId = apply(newUser("STUDENT"), publish(owner));

        assertThat(setStatus(owner, applicationId, "PENDING").statusCode()).isEqualTo(400);
    }

    @Test
    void missingStatusReturns400WithFieldErrors() throws Exception {
        TestUser owner = newUser("RECRUITER");
        String applicationId = apply(newUser("STUDENT"), publish(owner));

        var response = call("PATCH", "/opportunities/applications/" + applicationId + "/status", owner, "{}");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response).path("fieldErrors").has("status")).isTrue();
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

    private java.net.http.HttpResponse<String> setStatus(TestUser user, String applicationId, String status)
            throws Exception {
        return call("PATCH", "/opportunities/applications/" + applicationId + "/status", user,
                "{\"status\":\"" + status + "\"}");
    }
}
