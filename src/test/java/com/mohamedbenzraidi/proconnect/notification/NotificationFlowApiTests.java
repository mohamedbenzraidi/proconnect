package com.mohamedbenzraidi.proconnect.notification;

import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.Message;
import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import tools.jackson.databind.JsonNode;

import java.net.http.HttpResponse;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.after;
import static org.mockito.Mockito.clearInvocations;
import static org.mockito.Mockito.timeout;
import static org.mockito.Mockito.verify;

/** De l'action par HTTP jusqu'au message remis à Firebase : bon téléphone, texte français, données pour ouvrir l'écran. */
class NotificationFlowApiTests extends ApiTestSupport {

    @MockitoBean private FirebaseMessaging firebase;

    private TestUser sara;
    private TestUser omar;

    @BeforeEach
    void prepare() throws Exception {
        sara = named("Sara", "Amrani", "STUDENT");
        omar = named("Omar", "El Idrissi", "RECRUITER");
    }

    @Test
    void messageNamesItsSender() throws Exception {
        String conversation = json(ok(201, call("POST", "/messages", sara,
                "{\"recipientId\":\"" + omar.id() + "\",\"content\":\"Texte privé\"}"))).path("conversationId").asString();

        JsonNode push = received(omar);

        assertText(push, "Sara Amrani", "Vous a envoyé un message.");
        assertData(push, "NEW_MESSAGE", "conversationId", conversation, "senderId", sara.id(), "senderName", "Sara Amrani");
        assertThat(push.toString()).doesNotContain("Texte privé");
    }

    @Test
    void contactRequestAndItsAcceptanceNameTheOtherPerson() throws Exception {
        String id = json(ok(201, call("POST", "/connections/request", sara, "{\"receiverId\":\"" + omar.id() + "\"}")))
                .path("id").asString();
        JsonNode request = received(omar);
        assertText(request, "Nouvelle demande de contact", "Sara Amrani souhaite rejoindre votre réseau.");
        assertData(request, "CONNECTION_REQUEST", "connectionId", id);

        clearInvocations(firebase);
        ok(200, call("POST", "/connections/" + id + "/accept", omar, null));
        JsonNode accepted = received(sara);
        assertText(accepted, "Demande acceptée", "Omar El Idrissi fait maintenant partie de vos contacts.");
        assertData(accepted, "CONNECTION_ACCEPTED", "connectionId", id);
    }

    @Test
    void applicationAndItsAcceptanceNameTheOffer() throws Exception {
        String offer = publish();
        String id = apply(offer);
        JsonNode submitted = received(omar);
        assertText(submitted, "Nouvelle candidature", "Pour votre offre « Stage Java ».");
        assertData(submitted, "NEW_APPLICATION", "applicationId", id, "opportunityId", offer);

        clearInvocations(firebase);
        decide(id, "ACCEPTED");
        JsonNode accepted = received(sara);
        assertText(accepted, "Candidature acceptée", "Votre candidature à « Stage Java » est acceptée.");
        assertData(accepted, "APPLICATION_ACCEPTED", "applicationId", id, "opportunityId", offer);

        clearInvocations(firebase);
        decide(id, "ACCEPTED"); // même réponse une seconde fois
        assertNothingSent();
    }

    @Test
    void refusedApplicationIsAnnouncedWithoutSayingSoInTheTitle() throws Exception {
        String offer = publish();
        String id = apply(offer);
        received(omar);
        clearInvocations(firebase);

        decide(id, "REJECTED");

        JsonNode rejected = received(sara);
        assertText(rejected, "Réponse à votre candidature", "Votre candidature à « Stage Java » n'a pas été retenue.");
        assertData(rejected, "APPLICATION_REJECTED", "applicationId", id, "opportunityId", offer);
    }

    @Test
    void refusedActionSendsNothing() throws Exception {
        String offer = publish();
        apply(offer);
        received(omar);
        clearInvocations(firebase);

        assertThat(call("POST", "/opportunities/" + offer + "/apply", sara, null).statusCode()).isEqualTo(409);

        assertNothingSent();
    }

    @Test
    void phoneFollowsTheLastAccountAndStopsAfterUnregistering() throws Exception {
        registerPhone(omar, phoneOf(sara)); // Omar se connecte sur le téléphone de Sara
        ok(201, call("POST", "/connections/request", omar, "{\"receiverId\":\"" + sara.id() + "\"}"));
        assertNothingSent();

        ok(204, call("POST", "/devices/unregister", omar, "{\"token\":\"" + phoneOf(sara) + "\"}"));
        ok(204, call("POST", "/devices/unregister", omar, "{\"token\":\"" + phoneOf(omar) + "\"}"));
        ok(201, call("POST", "/messages", sara, "{\"recipientId\":\"" + omar.id() + "\",\"content\":\"Bonjour\"}"));
        assertNothingSent();
    }

    private TestUser named(String firstName, String lastName, String role) throws Exception {
        TestUser user = newUser(firstName, lastName, role);
        registerPhone(user, phoneOf(user));
        return user;
    }

    private static String phoneOf(TestUser user) {
        return "phone-" + user.id();
    }

    private void registerPhone(TestUser user, String token) throws Exception {
        ok(204, call("POST", "/devices/register", user, "{\"token\":\"" + token + "\"}"));
    }

    private String publish() throws Exception {
        return json(ok(201, call("POST", "/opportunities", omar, VALID_OPPORTUNITY))).path("id").asString();
    }

    private String apply(String offer) throws Exception {
        return json(ok(201, call("POST", "/opportunities/" + offer + "/apply", sara, null))).path("id").asString();
    }

    private void decide(String application, String status) throws Exception {
        ok(200, call("PATCH", "/opportunities/applications/" + application + "/status", omar, "{\"status\":\"" + status + "\"}"));
    }

    private static HttpResponse<String> ok(int status, HttpResponse<String> response) {
        assertThat(response.statusCode()).as(response.body()).isEqualTo(status);
        return response;
    }

    /** L'envoi se fait en arrière-plan, après la validation en base. Un seul message, sur le téléphone de cette personne. */
    private JsonNode received(TestUser user) throws Exception {
        ArgumentCaptor<Message> message = ArgumentCaptor.forClass(Message.class);
        verify(firebase, timeout(5_000)).send(message.capture());
        JsonNode push = NotificationServiceTests.json(message.getValue());
        assertThat(push.path("token").asString()).isEqualTo(phoneOf(user));
        return push;
    }

    private void assertNothingSent() throws Exception {
        verify(firebase, after(300).never()).send(any());
    }

    private static void assertText(JsonNode push, String title, String body) {
        assertThat(push.path("notification").path("title").asString()).isEqualTo(title);
        assertThat(push.path("notification").path("body").asString()).isEqualTo(body);
    }

    private static void assertData(JsonNode push, String type, String... keysAndValues) {
        JsonNode data = push.path("data");
        assertThat(data.path("type").asString()).isEqualTo(type);
        for (int i = 0; i < keysAndValues.length; i += 2) {
            assertThat(data.path(keysAndValues[i]).asString()).as(keysAndValues[i]).isEqualTo(keysAndValues[i + 1]);
        }
        assertThat(data.size()).as("aucune autre donnée").isEqualTo(keysAndValues.length / 2 + 1);
    }
}
