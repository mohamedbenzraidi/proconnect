package com.mohamedbenzraidi.proconnect.ai;

import com.mohamedbenzraidi.proconnect.ai.exception.AiTemporaryException;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

import java.net.InetSocketAddress;
import java.time.Duration;

import static org.assertj.core.api.Assertions.assertThatThrownBy;

class GeminiClientTests {

    private HttpServer server;

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    @Test
    void readTimeoutWhileReceivingBodyIsTemporary() throws Exception {
        // Gemini envoie les en-têtes puis tarde à envoyer le corps : cas vu en conditions réelles
        server = HttpServer.create(new InetSocketAddress("localhost", 0), 0);
        server.createContext("/", exchange -> {
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders(200, 100);
            exchange.getResponseBody().write('{');
            exchange.getResponseBody().flush();
            try {
                Thread.sleep(2_000);
            } catch (InterruptedException ignored) {
                Thread.currentThread().interrupt();
            }
            exchange.close();
        });
        server.start();
        GeminiClient client = new GeminiClient("key", "model", JsonMapper.builder().build(),
                "http://localhost:" + server.getAddress().getPort(), Duration.ofMillis(300));

        assertThatThrownBy(() -> client.generateText("hello")).isInstanceOf(AiTemporaryException.class);
    }
}
