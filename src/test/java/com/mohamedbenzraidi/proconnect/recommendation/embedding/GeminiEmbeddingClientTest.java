package com.mohamedbenzraidi.proconnect.recommendation.embedding;

import com.mohamedbenzraidi.proconnect.ai.exception.AiProviderException;
import com.mohamedbenzraidi.proconnect.ai.exception.AiTemporaryException;
import io.github.resilience4j.bulkhead.BulkheadFullException;
import io.github.resilience4j.bulkhead.BulkheadRegistry;
import io.github.resilience4j.circuitbreaker.CallNotPermittedException;
import io.github.resilience4j.circuitbreaker.CircuitBreakerRegistry;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.autoconfigure.EnableAutoConfiguration;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.util.AopTestUtils;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.net.SocketTimeoutException;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.client.ExpectedCount.times;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.*;
import static org.springframework.test.web.client.response.MockRestResponseCreators.*;

@SpringBootTest(classes = GeminiEmbeddingClientTest.Config.class,
        webEnvironment = SpringBootTest.WebEnvironment.NONE, properties = {
        "spring.docker.compose.enabled=false", "gemini.api.key=test-only",
        "resilience4j.retry.instances.geminiEmbedding.wait-duration=1ms"
})
class GeminiEmbeddingClientTest {
    @Configuration(proxyBeanMethods = false)
    @EnableAutoConfiguration(excludeName = "org.springframework.boot.jdbc.autoconfigure.DataSourceAutoConfiguration")
    @Import(GeminiEmbeddingClient.class)
    static class Config {}

    @Autowired GeminiEmbeddingClient client;
    @Autowired CircuitBreakerRegistry breakers;
    @Autowired BulkheadRegistry bulkheads;
    MockRestServiceServer server;
    static final String NAME = "geminiEmbedding";
    static final String URL = "https://generativelanguage.googleapis.com/v1beta/models/gemini-embedding-001:embedContent";

    @BeforeEach
    void bindMockTransport() {
        breakers.circuitBreaker(NAME).reset();
        GeminiEmbeddingClient target = AopTestUtils.getUltimateTargetObject(client);
        RestClient original = (RestClient) ReflectionTestUtils.getField(target, "client");
        var builder = original.mutate();
        server = MockRestServiceServer.bindTo(builder).build();
        ReflectionTestUtils.setField(target, "client", builder.build());
    }

    String vector(String first) {
        return "{\"embedding\":{\"values\":[" + first + ",0".repeat(767) + "]}}";
    }

    @Test
    void retriesTransientFailureWithCorrectRequestAndParses768Floats() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.SERVICE_UNAVAILABLE));
        server.expect(requestTo(URL)).andExpect(header("x-goog-api-key", "test-only"))
                .andExpect(jsonPath("$.taskType").value("SEMANTIC_SIMILARITY"))
                .andExpect(jsonPath("$.outputDimensionality").value(768))
                .andExpect(jsonPath("$.content.parts[0].text").value("sample"))
                .andRespond(withSuccess(vector("1"), MediaType.APPLICATION_JSON));
        float[] result = client.generateEmbedding("sample");
        assertEquals(768, result.length);
        assertEquals(1f, result[0]);
        server.verify();
    }

    @Test
    void socketTimeoutStopsAfterTwoAttempts() {
        server.expect(times(2), requestTo(URL)).andRespond(withException(new SocketTimeoutException()));
        assertThrows(AiTemporaryException.class, () -> client.generateEmbedding("sample"));
        server.verify();
    }

    @Test
    void quotaIsNotRetriedOrLeaked() {
        server.expect(requestTo(URL)).andRespond(withStatus(HttpStatus.TOO_MANY_REQUESTS).body("private detail"));
        var failure = assertThrowsExactly(AiProviderException.class, () -> client.generateEmbedding("sample"));
        assertFalse(failure.getMessage().contains("private detail"));
        server.verify();
    }

    @ParameterizedTest
    @ValueSource(strings = {"{}", "{", "{\"embedding\":{\"values\":[]}}", "{\"embedding\":{\"values\":[1]}}",
            "0", "null", "1e100", "\"NaN\"", "\"Infinity\""})
    void invalidResponseIsNotRetried(String input) {
        String body = input.startsWith("{") ? input : vector(input);
        server.expect(requestTo(URL)).andRespond(withSuccess(body, MediaType.APPLICATION_JSON));
        assertThrowsExactly(AiProviderException.class, () -> client.generateEmbedding("text"));
        server.verify();
    }

    @Test
    void circuitOpensAfterFiveProviderErrors() {
        server.expect(times(5), requestTo(URL)).andRespond(withServerError());
        for (int i=0; i<2; i++) {
            assertThrows(AiTemporaryException.class, () -> client.generateEmbedding("text"));
        }
        assertThrows(CallNotPermittedException.class, () -> client.generateEmbedding("text"));
        assertThrows(CallNotPermittedException.class, () -> client.generateEmbedding("text"));
        server.verify();
    }

    @Test
    void saturatedBulkheadRefusesSecondCallBeforeTransport() {
        var bulkhead = bulkheads.bulkhead(NAME);
        assertTrue(bulkhead.tryAcquirePermission());
        try {
            assertThrows(BulkheadFullException.class, () -> client.generateEmbedding("text"));
            server.verify();
        } finally {
            bulkhead.releasePermission();
        }
    }
}
