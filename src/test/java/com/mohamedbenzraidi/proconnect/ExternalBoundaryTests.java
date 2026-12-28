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
        var event = new MessageSentEvent("sender@example.test", "Sara Amrani", "recipient@example.test", message);

        new MessageNotificationListener(notifications).handleMessageSent(event);
        verify(notifications).sendToUser("recipient@example.test", NotificationType.NEW_MESSAGE,
                "Sara Amrani", "Vous a envoyé un message.",
                Map.of("conversationId", message.conversationId().toString(),
                        "senderId", message.senderId().toString(), "senderName", "Sara Amrani"));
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

        org.springframework.beans.factory.ObjectProvider<FirebaseMessaging> provider = mock();
        when(provider.getIfAvailable()).thenReturn(firebase);
        new NotificationService(provider, tokens, tokenService).sendToUser("recipient@example.test",
                NotificationType.NEW_MESSAGE, "Title", "Body", Map.of());

        verify(firebase, times(2)).send(any());
        verify(tokenService).removeInvalidToken("expired");
        verifyNoMoreInteractions(tokenService);
    }

    @Test
    void stompAuthorizesOnlyAuthenticatedPersonalSubscriptionsAndRejectsSends() {
        var interceptor = new WebSocketAuthInterceptor(mock(JwtAuthenticator.class));
        var channel = mock(MessageChannel.class);
        var authenticated = UsernamePasswordAuthenticationToken.authenticated("qa@example.test", null, List.of());
        for (var command : List.of(StompCommand.SUBSCRIBE, StompCommand.SEND)) {
            for (String destination : List.of("/user/queue/messages", "/queue/messages", "/user/other/queue/messages")) {
                for (boolean loggedIn : List.of(true, false)) {
                    var headers = StompHeaderAccessor.create(command);
                    headers.setDestination(destination);
                    if (loggedIn) headers.setUser(authenticated);
                    var frame = MessageBuilder.createMessage(new byte[0], headers.getMessageHeaders());
                    if (loggedIn && command == StompCommand.SUBSCRIBE && destination.equals("/user/queue/messages")) {
                        assertSame(frame, interceptor.preSend(frame, channel));
                    } else {
                        assertThrows(org.springframework.security.access.AccessDeniedException.class,
                                () -> interceptor.preSend(frame, channel));
                    }
                }
            }
        }
    }

    @Test
    void geminiProfileJsonPreservesStrengthsAndIgnoresThoughts() {
        var mapper = new tools.jackson.databind.ObjectMapper();
        var gemini = new com.mohamedbenzraidi.proconnect.ai.GeminiClient("test-only", "qa", mapper,
                "http://localhost", java.time.Duration.ofSeconds(5));
        var builder = org.springframework.web.client.RestClient.builder();
        var transport = org.springframework.test.web.client.MockRestServiceServer.bindTo(builder).build();
        org.springframework.test.util.ReflectionTestUtils.setField(gemini, "client", builder.build());
        String analysis = """
                {"profileScore":78,"strengths":["Java"],"improvements":[],"suggestedHeadline":"QA","missingSkills":[]}
                """;
        var parts = List.of(Map.of("thought", true, "text", "ignore"), Map.of("text", analysis));
        String response = mapper.writeValueAsString(Map.of("candidates", List.of(Map.of("content", Map.of("parts", parts)))));
        transport.expect(org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo("/qa:generateContent"))
                .andRespond(org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess(
                        response, org.springframework.http.MediaType.APPLICATION_JSON));
        var parsed = gemini.generateJson("summary", ProfileAnalysisResponse.class);
        assertEquals(List.of("Java"), parsed.strengths());
        assertEquals(78, parsed.profileScore());
        transport.verify();
    }
}
