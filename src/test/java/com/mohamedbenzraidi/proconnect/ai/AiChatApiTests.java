package com.mohamedbenzraidi.proconnect.ai;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.net.http.HttpResponse;
import java.util.List;
import java.util.stream.IntStream;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/** Coach de carrière : contexte transmis au modèle, limites de l'historique et du nombre de demandes. */
class AiChatApiTests extends ApiTestSupport {

    private TestUser student;

    @BeforeEach
    void prepare() throws Exception {
        student = newUser("STUDENT");
        when(aiClient.generateText(any())).thenReturn("Réponse du coach");
    }

    @Test
    void questionWithoutHistoryIsSentAlone() throws Exception {
        var response = chat("{\"message\":\"Comment me présenter ?\"}");

        assertThat(response.statusCode()).isEqualTo(200);
        assertThat(json(response).path("reply").asString()).isEqualTo("Réponse du coach");
        assertThat(prompt()).endsWith("Question de l'utilisateur: Comment me présenter ?\n")
                .doesNotContain("Échanges précédents");
    }

    @Test
    void nullOrEmptyHistoryIsTheSameAsNone() throws Exception {
        for (String history : List.of("null", "[]")) {
            assertThat(chat("{\"message\":\"Q\",\"history\":" + history + "}").statusCode()).as(history).isEqualTo(200);
        }
        ArgumentCaptor<String> prompts = ArgumentCaptor.forClass(String.class);
        verify(aiClient, times(2)).generateText(prompts.capture());
        assertThat(prompts.getAllValues()).noneMatch(p -> p.contains("Échanges précédents"));
    }

    @Test
    void historyComesBeforeTheQuestionFromOldestToNewest() throws Exception {
        assertThat(chat(withHistory(exchange("Q1", "R1"), exchange("Q2 à 50 % de %s", "R2"))).statusCode())
                .isEqualTo(200);

        assertThat(prompt()).endsWith("""
                Échanges précédents :
                Utilisateur : Q1
                Coach : R1
                Utilisateur : Q2 à 50 % de %s
                Coach : R2
                Question de l'utilisateur: Nouvelle question
                """);
    }

    @Test
    void tenExchangesAreAcceptedAndElevenRefused() throws Exception {
        assertThat(chat(withHistory(exchanges(10))).statusCode()).isEqualTo(200);
        assertThat(prompt()).contains("Utilisateur : Q1\n", "Utilisateur : Q10\n");

        var refused = chat(withHistory(exchanges(11)));

        assertThat(refused.statusCode()).isEqualTo(400);
        assertThat(json(refused).path("fieldErrors").has("history")).isTrue();
    }

    @Test
    void invalidExchangesAreRefusedWithoutCallingTheModel() throws Exception {
        for (String item : List.of("null", "{}", exchange(" ", "R"), exchange("Q", ""), "{\"question\":\"Q\"}",
                "{\"question\":null,\"reply\":\"R\"}", exchange("q".repeat(5001), "R"), exchange("Q", "r".repeat(10001)))) {
            String label = item.substring(0, Math.min(40, item.length()));
            var response = chat(withHistory(exchange("Q0", "R0"), item));
            assertThat(response.statusCode()).as(label).isEqualTo(400);
            assertThat(json(response).path("fieldErrors").propertyNames()).as(label)
                    .allMatch(field -> field.startsWith("history[1]")).isNotEmpty();
        }
        verify(aiClient, never()).generateText(any());
    }

    @Test
    void tooManyQuestionsGiveAFrenchMessageForThatUserOnly() throws Exception {
        for (int i = 0; i < 10; i++) assertThat(chat("{\"message\":\"Q\"}").statusCode()).isEqualTo(200);

        var refused = chat("{\"message\":\"Q\"}");

        assertThat(refused.statusCode()).isEqualTo(429);
        assertThat(json(refused).path("message").asString())
                .isEqualTo("Trop de demandes en peu de temps. Réessayez dans une minute.");
        assertThat(call("POST", "/ai/chat", newUser("STUDENT"), "{\"message\":\"Q\"}").statusCode()).isEqualTo(200);
    }

    private HttpResponse<String> chat(String body) throws Exception {
        return call("POST", "/ai/chat", student, body);
    }

    private String prompt() {
        ArgumentCaptor<String> prompt = ArgumentCaptor.forClass(String.class);
        verify(aiClient).generateText(prompt.capture());
        return prompt.getValue();
    }

    private static String withHistory(String... exchanges) {
        return "{\"message\":\"Nouvelle question\",\"history\":[" + String.join(",", exchanges) + "]}";
    }

    private static String[] exchanges(int count) {
        return IntStream.rangeClosed(1, count).mapToObj(i -> exchange("Q" + i, "R" + i))
                .toArray(String[]::new);
    }

    private static String exchange(String question, String reply) {
        return "{\"question\":\"" + question + "\",\"reply\":\"" + reply + "\"}";
    }
}
