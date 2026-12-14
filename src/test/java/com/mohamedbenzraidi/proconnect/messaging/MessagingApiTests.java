package com.mohamedbenzraidi.proconnect.messaging;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;

import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

class MessagingApiTests extends ApiTestSupport {

    @Test
    void conversationIsUniqueWhoeverStartsIt() throws Exception {
        TestUser alice = newUser("STUDENT");
        TestUser bob = newUser("RECRUITER");

        var startedByAlice = call("POST", "/conversations", alice, recipient(bob));
        var startedByBob = call("POST", "/conversations", bob, recipient(alice));
        String messageConversation = json(send(bob, alice, "Salut")).path("conversationId").asString();

        assertThat(startedByAlice.statusCode()).isEqualTo(201);
        assertThat(startedByBob.statusCode()).isEqualTo(201);
        String conversationId = json(startedByAlice).path("id").asString();
        assertThat(json(startedByBob).path("id").asString()).isEqualTo(conversationId);
        assertThat(messageConversation).isEqualTo(conversationId);
        assertThat(json(startedByAlice).path("userId").asString()).isEqualTo(bob.id());
        assertThat(json(call("GET", "/conversations", alice, null))).hasSize(1);
    }

    @Test
    void unreadCountCountsOnlyReceivedMessagesUntilHistoryIsRead() throws Exception {
        TestUser alice = newUser("STUDENT");
        TestUser bob = newUser("STUDENT");
        send(alice, bob, "Un");
        send(alice, bob, "Deux");

        JsonNode bobConversation = json(call("GET", "/conversations", bob, null)).path(0);
        assertThat(bobConversation.path("unreadCount").asLong()).isEqualTo(2);
        assertThat(bobConversation.path("lastMessage").asString()).isEqualTo("Deux");
        assertThat(json(call("GET", "/conversations", alice, null)).path(0).path("unreadCount").asLong()).isZero();

        String conversationId = bobConversation.path("id").asString();
        var history = call("GET", "/conversations/" + conversationId + "/messages", bob, null);

        assertThat(history.statusCode()).isEqualTo(200);
        assertThat(json(history)).hasSize(2);
        assertThat(json(history).path(0).path("content").asString()).isEqualTo("Un");
        assertThat(json(history).path(1).path("read").asBoolean()).isTrue();
        assertThat(json(call("GET", "/conversations", bob, null)).path(0).path("unreadCount").asLong()).isZero();
    }

    @Test
    void senderReadingHistoryDoesNotMarkMessagesAsRead() throws Exception {
        TestUser alice = newUser("STUDENT");
        TestUser bob = newUser("STUDENT");
        String conversationId = json(send(alice, bob, "Un")).path("conversationId").asString();

        call("GET", "/conversations/" + conversationId + "/messages", alice, null);

        assertThat(json(call("GET", "/conversations", bob, null)).path(0).path("unreadCount").asLong()).isEqualTo(1);
    }

    @Test
    void thirdPartyCannotReadConversation() throws Exception {
        TestUser alice = newUser("STUDENT");
        TestUser bob = newUser("STUDENT");
        TestUser eve = newUser("STUDENT");
        String conversationId = json(send(alice, bob, "Privé")).path("conversationId").asString();

        var response = call("GET", "/conversations/" + conversationId + "/messages", eve, null);

        assertThat(response.statusCode()).isEqualTo(403);
        assertThat(json(response).path("message").asString()).isNotBlank();
    }

    @Test
    void unknownConversationReturns404() throws Exception {
        var response = call("GET", "/conversations/" + UUID.randomUUID() + "/messages", newUser("STUDENT"), null);

        assertThat(response.statusCode()).isEqualTo(404);
    }

    @Test
    void messageToSelfReturns400() throws Exception {
        TestUser alice = newUser("STUDENT");

        assertThat(send(alice, alice, "Moi").statusCode()).isEqualTo(400);
    }

    @Test
    void blankMessageReturns400WithFieldErrors() throws Exception {
        TestUser alice = newUser("STUDENT");
        TestUser bob = newUser("STUDENT");

        var response = send(alice, bob, " ");

        assertThat(response.statusCode()).isEqualTo(400);
        assertThat(json(response).path("fieldErrors").has("content")).isTrue();
    }

    private java.net.http.HttpResponse<String> send(TestUser from, TestUser to, String content) throws Exception {
        return call("POST", "/messages", from,
                "{\"recipientId\":\"" + to.id() + "\",\"content\":\"" + content + "\"}");
    }

    private static String recipient(TestUser user) {
        return "{\"recipientId\":\"" + user.id() + "\"}";
    }
}
