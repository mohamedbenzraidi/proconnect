package com.mohamedbenzraidi.proconnect.notification;

import com.google.api.client.json.gson.GsonFactory;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

/** Contenu exact du message remis à Firebase, lu dans le JSON envoyé à Google. */
class NotificationServiceTests {

    private static final String EMAIL = "sara@example.com";
    private static final Map<NotificationType, String> CHANNELS = Map.of(
            NotificationType.NEW_MESSAGE, "messages",
            NotificationType.CONNECTION_REQUEST, "network",
            NotificationType.CONNECTION_ACCEPTED, "network",
            NotificationType.NEW_APPLICATION, "applications",
            NotificationType.APPLICATION_ACCEPTED, "applications",
            NotificationType.APPLICATION_REJECTED, "applications");

    private final FirebaseMessaging firebase = mock();
    private final ObjectProvider<FirebaseMessaging> provider = mock();
    private final DeviceTokenRepository tokens = mock();
    private final DeviceTokenService tokenService = mock();
    private final NotificationService service = new NotificationService(provider, tokens, tokenService);

    @BeforeEach
    void prepare() {
        when(provider.getIfAvailable()).thenReturn(firebase);
        when(tokens.findTokensByUserEmail(EMAIL)).thenReturn(List.of("phone"));
    }

    @ParameterizedTest
    @EnumSource(NotificationType.class)
    void eachTypeHasItsChannelAndHighPriority(NotificationType type) throws Exception {
        service.sendToUser(EMAIL, type, "Titre", "Texte", Map.of("opportunityId", "o-1"));

        JsonNode message = sent().getFirst();
        assertThat(message.path("android").path("notification").path("channel_id").asString()).isEqualTo(CHANNELS.get(type));
        assertThat(message.path("android").path("priority").asString()).isEqualTo("high");
        assertThat(message.path("android").path("notification").has("tag")).as("sans conversation, pas de tag").isFalse();
        assertThat(message.path("data").path("type").asString()).isEqualTo(type.name());
    }

    @Test
    void messagesOfAConversationShareATag() throws Exception {
        service.sendToUser(EMAIL, NotificationType.NEW_MESSAGE, "Omar Test", "Vous a envoyé un message.",
                Map.of("conversationId", "c-1", "senderId", "u-2", "senderName", "Omar Test"));

        JsonNode message = sent().getFirst();
        assertThat(message.path("android").path("notification").path("tag").asString()).isEqualTo("c-1");
        assertThat(message.path("token").asString()).isEqualTo("phone");
        assertThat(message.path("notification").path("title").asString()).isEqualTo("Omar Test");
        assertThat(message.path("notification").path("body").asString()).isEqualTo("Vous a envoyé un message.");
        assertThat(message.path("data")).isEqualTo(JsonMapper.shared().readTree("""
                {"conversationId":"c-1","senderId":"u-2","senderName":"Omar Test","type":"NEW_MESSAGE"}"""));
    }

    @Test
    void everyPhoneIsNotifiedEvenAfterATemporaryFailure() throws Exception {
        when(tokens.findTokensByUserEmail(EMAIL)).thenReturn(List.of("phone", "tablet"));
        FirebaseMessagingException unavailable = mock();
        when(unavailable.getMessagingErrorCode()).thenReturn(MessagingErrorCode.UNAVAILABLE);
        when(firebase.send(any())).thenThrow(unavailable).thenReturn("id");

        service.sendToUser(EMAIL, NotificationType.CONNECTION_REQUEST, "Titre", "Texte", Map.of());

        assertThat(sent()).extracting(m -> m.path("token").asString()).containsExactly("phone", "tablet");
        verifyNoInteractions(tokenService); // le téléphone reste enregistré
    }

    @Test
    void nothingIsSentWithoutFirebaseOrWithoutPhone() throws Exception {
        when(tokens.findTokensByUserEmail(EMAIL)).thenReturn(List.of());
        service.sendToUser(EMAIL, NotificationType.NEW_MESSAGE, "Titre", "Texte", Map.of());
        when(provider.getIfAvailable()).thenReturn(null);
        service.sendToUser(EMAIL, NotificationType.NEW_MESSAGE, "Titre", "Texte", Map.of());

        verify(firebase, never()).send(any());
    }

    private List<JsonNode> sent() throws Exception {
        ArgumentCaptor<Message> messages = ArgumentCaptor.forClass(Message.class);
        verify(firebase, atLeastOnce()).send(messages.capture());
        return messages.getAllValues().stream().map(NotificationServiceTests::json).toList();
    }

    static JsonNode json(Message message) {
        try {
            return JsonMapper.shared().readTree(GsonFactory.getDefaultInstance().toString(message));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
