package com.mohamedbenzraidi.proconnect;

import com.mohamedbenzraidi.proconnect.ai.AiRateLimiter;
import com.mohamedbenzraidi.proconnect.auth.*;
import com.mohamedbenzraidi.proconnect.common.exception.ApiException;
import com.mohamedbenzraidi.proconnect.connection.*;
import com.mohamedbenzraidi.proconnect.connection.event.ConnectionAcceptedEvent;
import com.mohamedbenzraidi.proconnect.messaging.*;
import com.mohamedbenzraidi.proconnect.opportunity.*;
import com.mohamedbenzraidi.proconnect.opportunity.dto.CreateOpportunityRequest;
import com.mohamedbenzraidi.proconnect.security.JwtService;
import com.mohamedbenzraidi.proconnect.user.*;
import io.jsonwebtoken.ExpiredJwtException;
import org.junit.jupiter.api.Test;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.web.server.ResponseStatusException;

import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CoreServiceTests {
    private static final String TEST_KEY = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=";

    @Test
    void duplicateRegistrationIsRejectedBeforeEncodingOrIssuingToken() {
        var users = mock(UserRepository.class);
        var encoder = mock(PasswordEncoder.class);
        var jwt = mock(JwtService.class);
        when(users.existsByEmailIgnoreCase("student@example.test")).thenReturn(true);

        var request = new RegisterRequest("Test", "Student", " Student@Example.test ",
                Role.STUDENT, "password123");
        var error = assertThrows(ApiException.class, () -> new AuthService(users, encoder, jwt).register(request));
        assertEquals(HttpStatus.CONFLICT, error.getStatus());
        verifyNoInteractions(encoder, jwt);
    }

    @Test
    void wrongPasswordDoesNotIssueToken() {
        var users = mock(UserRepository.class);
        var encoder = mock(PasswordEncoder.class);
        var jwt = mock(JwtService.class);
        var student = user("student@example.test", Role.STUDENT);
        when(users.findByEmailIgnoreCase(student.getEmail())).thenReturn(Optional.of(student));

        var error = assertThrows(ApiException.class, () -> new AuthService(users, encoder, jwt)
                .login(new LoginRequest(student.getEmail(), "wrong password")));
        assertEquals(HttpStatus.UNAUTHORIZED, error.getStatus());
        verify(encoder).matches("wrong password", student.getPasswordHash());
        verifyNoInteractions(jwt);
    }

    @Test
    void publicRegistrationRejectsAdminBeforePersistingAnAccount() {
        var users = mock(UserRepository.class);
        var encoder = mock(PasswordEncoder.class);
        var jwt = mock(JwtService.class);
        var request = new RegisterRequest("Test", "Admin", "admin@example.test",
                Role.ADMIN, "password123");

        var error = assertThrows(ApiException.class,
                () -> new AuthService(users, encoder, jwt).register(request));
        assertEquals(HttpStatus.BAD_REQUEST, error.getStatus());
        verifyNoInteractions(users, encoder, jwt);
    }

    @Test
    void expiredJwtIsRejectedWithoutWaiting() {
        var jwt = new JwtService(TEST_KEY, -60_000);
        String token = jwt.generateToken(user("student@example.test", Role.STUDENT));
        assertThrows(ExpiredJwtException.class, () -> jwt.extractUserId(token));
    }

    @Test
    void receiverCanAcceptAndSenderCanRemoveConnection() {
        var connections = mock(ConnectionRepository.class);
        var events = mock(ApplicationEventPublisher.class);
        var service = new ConnectionServiceImpl(connections, mock(UserRepository.class), events);
        var sender = user("sender@example.test", Role.STUDENT);
        var receiver = user("receiver@example.test", Role.STUDENT);
        var connection = new Connection(sender, receiver, ConnectionStatus.PENDING);
        UUID id = UUID.randomUUID();
        ReflectionTestUtils.setField(connection, "id", id);
        when(connections.findById(id)).thenReturn(Optional.of(connection));
        when(connections.save(connection)).thenReturn(connection);

        var denied = assertThrows(ApiException.class, () -> service.acceptRequest(id, sender.getEmail()));
        assertEquals(HttpStatus.FORBIDDEN, denied.getStatus());
        service.acceptRequest(id, receiver.getEmail());
        assertEquals(ConnectionStatus.ACCEPTED, connection.getStatus());
        verify(events).publishEvent(any(ConnectionAcceptedEvent.class));

        var outsider = assertThrows(ApiException.class, () -> service.removeConnection(id, "other@example.test"));
        assertEquals(HttpStatus.FORBIDDEN, outsider.getStatus());
        service.removeConnection(id, sender.getEmail());
        verify(connections).delete(connection);
    }

    @Test
    void reversePendingRequestDoesNotCreateDuplicate() {
        var connections = mock(ConnectionRepository.class);
        var users = mock(UserRepository.class);
        var events = mock(ApplicationEventPublisher.class);
        var sender = user("sender@example.test", Role.STUDENT);
        var receiver = user("receiver@example.test", Role.STUDENT);
        when(users.findByEmailIgnoreCase(sender.getEmail())).thenReturn(Optional.of(sender));
        when(users.findById(receiver.getId())).thenReturn(Optional.of(receiver));
        when(connections.existsBySenderAndReceiver(receiver, sender)).thenReturn(true);

        var service = new ConnectionServiceImpl(connections, users, events);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class,
                () -> service.sendRequest(sender.getEmail(), receiver.getId())).getStatus());
        verify(connections, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void opportunityServiceRejectsNonRecruiterEvenOutsideHttp() {
        var opportunities = mock(OpportunityRepository.class);
        var users = mock(UserRepository.class);
        var service = new OpportunityServiceImpl(opportunities, users, mock(ApplicationRepository.class),
                mock(ApplicationEventPublisher.class));
        var student = user("student@example.test", Role.STUDENT);
        when(users.findByEmail(student.getEmail())).thenReturn(Optional.of(student));
        var request = new CreateOpportunityRequest("Internship", "Lab", "Academic project",
                "Remote", "STAGE", null);

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> service.create(request, student.getEmail())).getStatus());
        verifyNoInteractions(opportunities);
    }

    @Test
    void nonOwnerCannotReadApplicationsAndDuplicateApplicantCannotApplyAgain() {
        var opportunities = mock(OpportunityRepository.class);
        var users = mock(UserRepository.class);
        var applications = mock(ApplicationRepository.class);
        var events = mock(ApplicationEventPublisher.class);
        var service = new OpportunityServiceImpl(opportunities, users, applications, events);
        var recruiter = user("owner@example.test", Role.RECRUITER);
        var student = user("student@example.test", Role.STUDENT);
        var opportunity = new Opportunity("Internship", "Example", "Description", "Remote",
                "Internship", "Java", recruiter);
        UUID id = UUID.randomUUID();
        when(opportunities.findById(id)).thenReturn(Optional.of(opportunity));
        when(users.findByEmailIgnoreCase(student.getEmail())).thenReturn(Optional.of(student));
        when(applications.existsByOpportunityAndApplicant(opportunity, student)).thenReturn(true);

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> service.getApplicationsForOpportunity(id, student.getEmail())).getStatus());
        assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class,
                () -> service.apply(id, student.getEmail())).getStatus());
        verify(applications, never()).save(any());
        verifyNoInteractions(events);
    }

    @Test
    void aiLimitIsScopedToUserAndAction() {
        var limiter = new AiRateLimiter();
        UUID userId = UUID.randomUUID();
        limiter.checkLimit(userId, "chat", 1);
        assertEquals(HttpStatus.TOO_MANY_REQUESTS, assertThrows(ResponseStatusException.class,
                () -> limiter.checkLimit(userId, "chat", 1)).getStatusCode());
        assertDoesNotThrow(() -> limiter.checkLimit(userId, "match", 1));
        assertDoesNotThrow(() -> limiter.checkLimit(UUID.randomUUID(), "chat", 1));
    }

    @Test
    void conversationHistoryRejectsNonParticipantsBeforeReadingMessages() {
        var users = mock(UserRepository.class);
        var conversations = mock(ConversationRepository.class);
        var messages = mock(MessageRepository.class);
        var service = new MessageService(conversations, messages, users, mock(ApplicationEventPublisher.class));
        var first = user("first@example.test", Role.STUDENT);
        var second = user("second@example.test", Role.STUDENT);
        var outsider = user("outsider@example.test", Role.STUDENT);
        UUID id = UUID.randomUUID();
        when(users.findByEmailIgnoreCase(outsider.getEmail())).thenReturn(Optional.of(outsider));
        when(conversations.findById(id)).thenReturn(Optional.of(new Conversation(first, second)));

        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class,
                () -> service.getMessages(id, outsider.getEmail())).getStatus());
        verifyNoInteractions(messages);
    }

    private static User user(String email, Role role) {
        User user = new User("Test", "Person", email, role, "stored-hash");
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        return user;
    }
}
