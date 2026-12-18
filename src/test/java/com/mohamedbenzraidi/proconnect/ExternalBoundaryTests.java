package com.mohamedbenzraidi.proconnect;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.MessagingErrorCode;
import com.mohamedbenzraidi.proconnect.ai.AiAnalysisCacheService;
import com.mohamedbenzraidi.proconnect.ai.AiClient;
import com.mohamedbenzraidi.proconnect.ai.dto.ProfileAnalysisResponse;
import com.mohamedbenzraidi.proconnect.ai.exception.AiTemporaryException;
import com.mohamedbenzraidi.proconnect.common.cache.CacheConfig;
import com.mohamedbenzraidi.proconnect.common.exception.GlobalExceptionHandler;
import com.mohamedbenzraidi.proconnect.messaging.WebSocketAuthInterceptor;
import com.mohamedbenzraidi.proconnect.messaging.dto.MessageDto;
import com.mohamedbenzraidi.proconnect.messaging.event.MessageSentEvent;
import com.mohamedbenzraidi.proconnect.notification.*;
import com.mohamedbenzraidi.proconnect.notification.listener.MessageNotificationListener;
import com.mohamedbenzraidi.proconnect.security.JwtAuthenticator;
import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.AnnotationConfigApplicationContext;
import org.springframework.messaging.MessageChannel;
import org.springframework.messaging.simp.stomp.StompCommand;
import org.springframework.messaging.simp.stomp.StompHeaderAccessor;
import org.springframework.messaging.support.MessageBuilder;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ExternalBoundaryTests {
    @Test
    void stompConnectRequiresBearerAndBindsAuthenticatedPrincipal() {
        var jwt = mock(JwtAuthenticator.class);
        var interceptor = new WebSocketAuthInterceptor(jwt);
        var channel = mock(MessageChannel.class);
        var headers = StompHeaderAccessor.create(StompCommand.CONNECT);
        headers.setLeaveMutable(true);
        var missing = MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
        assertThrows(BadCredentialsException.class, () -> interceptor.preSend(missing, channel));

        var authentication = UsernamePasswordAuthenticationToken.authenticated("student@example.test", null, List.of());
        when(jwt.authenticate("fixture-token")).thenReturn(authentication);
        headers.setNativeHeader("Authorization", "Bearer fixture-token");
        var valid = MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
        assertSame(valid, interceptor.preSend(valid, channel));
        assertSame(authentication, headers.getUser());
    }

    @Test
    void successfulAiAnalysisIsCachedButTemporaryFailureCanRecover() {
        var provider = mock(AiClient.class);
        var response = new ProfileAnalysisResponse(80, List.of(), List.of(), "Java developer", List.of());
        var unavailable = new AiTemporaryException("provider unavailable", null);
        when(provider.generateJson("profile summary", ProfileAnalysisResponse.class))
                .thenThrow(unavailable).thenReturn(response);

        try (var context = new AnnotationConfigApplicationContext()) {
            context.registerBean(AiClient.class, () -> provider);
            context.register(CacheConfig.class, AiAnalysisCacheService.class);
            context.refresh();
            var service = context.getBean(AiAnalysisCacheService.class);
            assertThrows(RuntimeException.class, () -> service.analyzeProfile("profile-v1", "profile summary"));
            assertEquals(503, new GlobalExceptionHandler().handleUnavailable(unavailable).getStatus());
            assertEquals(response, service.analyzeProfile("profile-v1", "profile summary"));
            assertEquals(response, service.analyzeProfile("profile-v1", "profile summary"));
            verify(provider, times(2)).generateJson("profile summary", ProfileAnalysisResponse.class);
        }
    }

    @Test
    void messageEventRoutesNotificationToRecipient() {
        var notifications = mock(NotificationService.class);
        UUID conversationId = UUID.randomUUID();
        var message = new MessageDto(UUID.randomUUID(), conversationId, UUID.randomUUID(),
                UUID.randomUUID(), "private body", Instant.now(), false);
        var event = new MessageSentEvent("sender@example.test", "recipient@example.test", message);

        new MessageNotificationListener(notifications).handleMessageSent(event);
        verify(notifications).sendToUser("recipient@example.test", NotificationType.NEW_MESSAGE,
                "New message", "You have received a new private message.",
                Map.of("conversationId", conversationId.toString()));
    }

    @Test
    void unregisteredFirebaseTokenIsRemovedAndOtherDevicesAreStillNotified() throws Exception {
        var firebase = mock(FirebaseMessaging.class);
        var tokens = mock(DeviceTokenRepository.class);
        var tokenService = mock(DeviceTokenService.class);
        var unregistered = mock(FirebaseMessagingException.class);
        when(unregistered.getMessagingErrorCode()).thenReturn(MessagingErrorCode.UNREGISTERED);
        when(tokens.findTokensByUserEmail("recipient@example.test")).thenReturn(List.of("expired", "active"));
        when(firebase.send(any())).thenThrow(unregistered).thenReturn("firebase-message-id");

        new NotificationService(firebase, tokens, tokenService).sendToUser("recipient@example.test",
                NotificationType.NEW_MESSAGE, "Title", "Body", Map.of());

        verify(firebase, times(2)).send(any());
        verify(tokenService).removeInvalidToken("expired");
        verifyNoMoreInteractions(tokenService);
    }
}
