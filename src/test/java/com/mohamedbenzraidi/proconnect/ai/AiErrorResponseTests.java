package com.mohamedbenzraidi.proconnect.ai;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import com.mohamedbenzraidi.proconnect.ai.dto.ProfileAnalysisResponse;
import com.mohamedbenzraidi.proconnect.ai.exception.AiProviderException;
import com.mohamedbenzraidi.proconnect.ai.exception.AiTemporaryException;
import org.junit.jupiter.api.Test;

import java.net.http.HttpResponse;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

class AiErrorResponseTests extends ApiTestSupport {

    @Test
    void temporaryFailureReturns503ProblemDetail() throws Exception {
        when(aiClient.generateText(any())).thenThrow(new AiTemporaryException("timeout", null));

        var response = call("POST", "/ai/chat", newUser("STUDENT"), "{\"message\":\"hi\"}");

        assertProblem(response, 503);
    }

    @Test
    void providerFailureReturns502ProblemDetail() throws Exception {
        when(aiClient.generateText(any())).thenThrow(new AiProviderException("bad response"));

        var response = call("POST", "/ai/chat", newUser("STUDENT"), "{\"message\":\"hi\"}");

        assertProblem(response, 502);
    }

    @Test
    void temporaryFailureOnStructuredAnalysisReturns503AndIsNotCached() throws Exception {
        TestUser user = newUser("STUDENT");
        call("GET", "/profile/me", user, null);
        when(aiClient.generateJson(any(), eq(ProfileAnalysisResponse.class)))
                .thenThrow(new AiTemporaryException("timeout", null))
                .thenReturn(new ProfileAnalysisResponse(70, List.of(), List.of(), "", List.of()));

        assertProblem(call("POST", "/ai/analyze-profile", user, null), 503);

        var retry = call("POST", "/ai/analyze-profile", user, null);
        assertThat(retry.statusCode()).isEqualTo(200);
        assertThat(json(retry).path("profileScore").asInt()).isEqualTo(70);
    }

    private void assertProblem(HttpResponse<String> response, int status) {
        assertThat(response.statusCode()).isEqualTo(status);
        assertThat(response.headers().firstValue("Content-Type")).hasValueSatisfying(
                contentType -> assertThat(contentType).startsWith("application/problem+json"));
        assertThat(json(response).path("status").asInt()).isEqualTo(status);
        assertThat(json(response).path("title").asString()).isNotBlank();
        assertThat(json(response).path("detail").asString()).isNotBlank();
    }
}
