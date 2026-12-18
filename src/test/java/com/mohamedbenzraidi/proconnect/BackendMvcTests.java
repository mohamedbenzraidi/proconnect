package com.mohamedbenzraidi.proconnect;

import com.mohamedbenzraidi.proconnect.ai.AiController;
import com.mohamedbenzraidi.proconnect.ai.AiService;
import com.mohamedbenzraidi.proconnect.auth.*;
import com.mohamedbenzraidi.proconnect.connection.*;
import com.mohamedbenzraidi.proconnect.messaging.*;
import com.mohamedbenzraidi.proconnect.opportunity.*;
import com.mohamedbenzraidi.proconnect.profile.*;
import com.mohamedbenzraidi.proconnect.security.*;
import com.mohamedbenzraidi.proconnect.user.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.http.HttpMethod;
import org.springframework.test.context.TestPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest({AuthController.class, ProfileController.class, ConnectionController.class,
        OpportunityController.class, MessageController.class, AiController.class})
@Import({SecurityConfig.class, JwtAuthenticationFilter.class, JwtAuthenticator.class, JwtService.class})
@TestPropertySource(properties = {
        "app.jwt.secret=AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=",
        "app.jwt.expiration-ms=60000"
})
class BackendMvcTests {
    @Autowired MockMvc mvc;
    @Autowired JwtService jwtService;
    @MockitoBean AuthService authService;
    @MockitoBean ProfileService profileService;
    @MockitoBean ConnectionService connectionService;
    @MockitoBean OpportunityService opportunityService;
    @MockitoBean MessageService messageService;
    @MockitoBean AiService aiService;
    @MockitoBean UserRepository users;

    @Test
    void invalidRegistrationReturnsFieldErrors() throws Exception {
        mvc.perform(post("/api/v1/auth/register").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.email").exists());
        verifyNoInteractions(authService);
    }

    @Test
    void validLoginReturnsToken() throws Exception {
        when(authService.login(new LoginRequest("student@example.test", "password123")))
                .thenReturn(new AuthResponse("sample-token", UUID.randomUUID().toString(),
                        "student@example.test", "Test", "Student"));

        mvc.perform(post("/api/v1/auth/login").contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {"email":"student@example.test","password":"password123"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").value("sample-token"));
    }

    @Test
    void profileRejectsMissingAndMalformedTokens() throws Exception {
        mvc.perform(get("/api/v1/profile/me")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/profile/me").header("Authorization", "Bearer malformed"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(profileService);
    }

    @Test
    void signedTokenResolvesProfileAndSearchUsingCurrentIdentity() throws Exception {
        User user = new User("Test", "Student", "student@example.test", Role.STUDENT, "unused");
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        when(connectionService.searchUsers("java", user.getEmail())).thenReturn(List.of());
        String bearer = "Bearer " + jwtService.generateToken(user);

        mvc.perform(get("/api/v1/profile/me").header("Authorization", bearer))
                .andExpect(status().isOk());
        mvc.perform(get("/api/v1/users/search").param("query", "java").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(content().json("[]"));
        verify(profileService).getProfileByEmail(user.getEmail());
    }

    @Test
    void publicOpportunityListAndProtectedConversationsHaveExpectedAccess() throws Exception {
        when(opportunityService.findAll()).thenReturn(List.of());
        mvc.perform(get("/api/v1/opportunities")).andExpect(status().isOk()).andExpect(content().json("[]"));
        mvc.perform(get("/api/v1/conversations")).andExpect(status().isUnauthorized());
        verifyNoInteractions(messageService);
    }

    @Test
    void privateApplicationReadsRequireAuthentication() throws Exception {
        mvc.perform(get("/api/v1/opportunities/my-applications")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/opportunities/" + UUID.randomUUID() + "/applications"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(opportunityService);
    }

    @ParameterizedTest
    @CsvSource({"STUDENT,403", "ADMIN,403", "RECRUITER,400"})
    void opportunityCreationChecksRoleBeforeValidatingBody(Role role, int expectedStatus) throws Exception {
        mvc.perform(post("/api/v1/opportunities")
                        .header("Authorization", bearerFor(role))
                        .contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().is(expectedStatus));
        verifyNoInteractions(opportunityService);
    }

    @ParameterizedTest
    @CsvSource(delimiter = '|', value = {
            "POST | /api/v1/profile/skills | {} | name",
            "POST | /api/v1/profile/experiences | {} | company",
            "POST | /api/v1/profile/education | {} | institution",
            "POST | /api/v1/ai/chat | {\"message\":\"   \"} | message",
            "POST | /api/v1/connections/request | {} | receiverId"
    })
    void invalidBodiesReturnFieldErrors(String method, String path, String body, String field) throws Exception {
        mvc.perform(request(HttpMethod.valueOf(method), path).header("Authorization", bearerFor(Role.STUDENT))
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors." + field).exists());
        verifyNoInteractions(profileService, aiService, connectionService);
    }

    @Test
    void profileUpdatePreservesOptionalFieldsAndRejectsOverlongHeadline() throws Exception {
        String bearer = bearerFor(Role.STUDENT);
        mvc.perform(put("/api/v1/profile/me").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON).content("{\"headline\":\"Java student\"}"))
                .andExpect(status().isOk());
        mvc.perform(put("/api/v1/profile/me").header("Authorization", bearer)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"headline\":\"" + "a".repeat(256) + "\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.headline").exists());
        verify(profileService).updateProfile(eq("student@example.test"), any());
    }

    private String bearerFor(Role role) {
        User user = new User("Test", "User", "student@example.test", role, "unused");
        ReflectionTestUtils.setField(user, "id", UUID.randomUUID());
        when(users.findById(user.getId())).thenReturn(Optional.of(user));
        return "Bearer " + jwtService.generateToken(user);
    }
}
