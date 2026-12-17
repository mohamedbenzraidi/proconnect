package com.mohamedbenzraidi.proconnect.messaging;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.messaging.converter.CompositeMessageConverter;
import org.springframework.messaging.converter.JacksonJsonMessageConverter;
import org.springframework.messaging.converter.StringMessageConverter;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.messaging.simp.user.SimpUser;
import org.springframework.messaging.simp.user.SimpUserRegistry;
import org.springframework.web.socket.WebSocketHttpHeaders;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;

import java.lang.reflect.Type;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.awaitility.Awaitility.await;

class WebSocketMessagingTests extends ApiTestSupport {

    private static final String QUEUE = "/user/queue/messages";

    @Autowired SimpUserRegistry userRegistry;

    private final WebSocketStompClient stompClient = new WebSocketStompClient(new StandardWebSocketClient());

    {
        stompClient.setMessageConverter(new CompositeMessageConverter(
                List.of(new StringMessageConverter(), new JacksonJsonMessageConverter())));
    }

    @AfterEach
    void stopClient() {
        stompClient.stop();
    }

    @Test
    void connectWithoutJwtIsRejected() {
        var handler = new RecordingHandler();

        assertThatThrownBy(() -> connect(null, handler)).isInstanceOf(ExecutionException.class);
        assertThat(handler.errorFrames).isNotEmpty();
    }

    @Test
    void connectWithInvalidJwtIsRejected() {
        var handler = new RecordingHandler();

        assertThatThrownBy(() -> connect("not-a-jwt", handler)).isInstanceOf(ExecutionException.class);
        assertThat(handler.errorFrames).isNotEmpty();
    }

    @Test
    void messageSentOverRestReachesRecipientAndSender() throws Exception {
        TestUser alice = newUser("STUDENT");
        TestUser bob = newUser("RECRUITER");
        var aliceHandler = new RecordingHandler();
        var bobHandler = new RecordingHandler();
        StompSession aliceSession = connect(alice.token(), aliceHandler);
        StompSession bobSession = connect(bob.token(), bobHandler);
        aliceSession.subscribe(QUEUE, aliceHandler);
        bobSession.subscribe(QUEUE, bobHandler);
        awaitSubscription(alice.email());
        awaitSubscription(bob.email());

        var sent = call("POST", "/messages", alice,
                "{\"recipientId\":\"" + bob.id() + "\",\"content\":\"Bonjour\"}");
        assertThat(sent.statusCode()).isEqualTo(201);
        String messageId = json(sent).path("id").asString();

        Map<?, ?> received = bobHandler.payloads.poll(5, TimeUnit.SECONDS);
        Map<?, ?> echoed = aliceHandler.payloads.poll(5, TimeUnit.SECONDS);
        assertThat(received).isNotNull();
        assertThat(received.get("id")).isEqualTo(messageId);
        assertThat(received.get("content")).isEqualTo("Bonjour");
        assertThat(received.get("senderId")).isEqualTo(alice.id());
        assertThat(echoed).isNotNull();
        assertThat(echoed.get("id")).isEqualTo(messageId);
    }

    @Test
    void messageIsNotDeliveredToThirdParty() throws Exception {
        TestUser alice = newUser("STUDENT");
        TestUser bob = newUser("STUDENT");
        TestUser eve = newUser("STUDENT");
        var eveHandler = new RecordingHandler();
        connect(eve.token(), eveHandler).subscribe(QUEUE, eveHandler);
        awaitSubscription(eve.email());

        assertThat(call("POST", "/messages", alice,
                "{\"recipientId\":\"" + bob.id() + "\",\"content\":\"Privé\"}").statusCode()).isEqualTo(201);

        assertThat(eveHandler.payloads.poll(1, TimeUnit.SECONDS)).isNull();
    }

    @Test
    void stompSendIsRejected() throws Exception {
        TestUser alice = newUser("STUDENT");
        var handler = new RecordingHandler();
        StompSession session = connect(alice.token(), handler);

        session.send("/app/chat", Map.of("content", "hi"));

        awaitClosedWithError(session, handler);
    }

    @Test
    void subscribingToAnotherDestinationIsRejected() throws Exception {
        TestUser alice = newUser("STUDENT");
        TestUser bob = newUser("STUDENT");
        var handler = new RecordingHandler();
        StompSession session = connect(alice.token(), handler);

        session.subscribe("/user/" + bob.email() + "/queue/messages", handler);

        awaitClosedWithError(session, handler);
    }

    @Test
    void subscribingToBrokerQueueDirectlyIsRejected() throws Exception {
        TestUser alice = newUser("STUDENT");
        var handler = new RecordingHandler();
        StompSession session = connect(alice.token(), handler);

        session.subscribe("/queue/messages", handler);

        awaitClosedWithError(session, handler);
    }

    private StompSession connect(String token, RecordingHandler handler) throws Exception {
        var connectHeaders = new StompHeaders();
        if (token != null) {
            connectHeaders.add("Authorization", "Bearer " + token);
        }
        CompletableFuture<StompSession> future = stompClient.connectAsync(
                "ws://localhost:" + port() + "/ws", new WebSocketHttpHeaders(), connectHeaders, handler);
        return future.get(5, TimeUnit.SECONDS);
    }

    private void awaitSubscription(String email) {
        await().atMost(Duration.ofSeconds(5)).until(() -> {
            SimpUser user = userRegistry.getUser(email);
            return user != null && user.getSessions().stream()
                    .anyMatch(session -> session.getSubscriptions().stream()
                            .anyMatch(subscription -> QUEUE.equals(subscription.getDestination())));
        });
    }

    private void awaitClosedWithError(StompSession session, RecordingHandler handler) {
        await().atMost(Duration.ofSeconds(5)).until(() -> !session.isConnected());
        assertThat(handler.errorFrames).isNotEmpty();
    }

    /** Enregistre les messages reçus (MESSAGE) et les trames ERROR envoyées par le serveur. */
    private static class RecordingHandler extends StompSessionHandlerAdapter {
        final BlockingQueue<Map<?, ?>> payloads = new LinkedBlockingQueue<>();
        final BlockingQueue<StompHeaders> errorFrames = new LinkedBlockingQueue<>();

        @Override
        public Type getPayloadType(StompHeaders headers) {
            return headers.getSubscription() != null ? Map.class : String.class;
        }

        @Override
        public void handleFrame(StompHeaders headers, Object payload) {
            if (headers.getSubscription() != null) {
                payloads.add((Map<?, ?>) payload);
            } else {
                errorFrames.add(headers);
            }
        }
    }
}
