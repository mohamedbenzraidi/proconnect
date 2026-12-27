package com.mohamedbenzraidi.proconnect.recommendation.controller;

import com.mohamedbenzraidi.proconnect.ApiTestSupport;
import com.mohamedbenzraidi.proconnect.opportunity.Opportunity;
import com.mohamedbenzraidi.proconnect.opportunity.OpportunityRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import tools.jackson.databind.JsonNode;

import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Recommandations par HTTP sur H2, sans embeddings : le score vient uniquement des règles.
 * La base est partagée avec les autres tests : chaque test utilise une compétence qui n'existe nulle part ailleurs.
 */
class RecommendationApiTests extends ApiTestSupport {

    private static final String FEED = "/recommendations/opportunities";

    @Autowired private OpportunityRepository opportunities;

    private String skill;
    private TestUser student;
    private TestUser recruiter;

    @BeforeEach
    void prepare() throws Exception {
        skill = "skill" + UUID.randomUUID();
        student = newUser("STUDENT");
        recruiter = newUser("RECRUITER");
    }

    // --- Offres recommandées ---

    @Test
    void feedPutsTheMatchingOfferFirstAndExplainsWhy() throws Exception {
        addSkill(student, skill);
        publish("autre" + skill);
        String matching = publish(skill);

        JsonNode page = get(FEED, student);

        JsonNode first = page.path("items").path(0);
        assertThat(first.path("opportunity").path("id").asString()).isEqualTo(matching);
        assertThat(first.path("opportunity").path("recruiterId").asString()).isEqualTo(recruiter.id());
        assertThat(first.path("match").path("score").asDouble()).isEqualTo(100);
        assertThat(first.path("match").path("mode").asString()).isEqualTo("RULE_BASED");
        assertThat(first.path("match").path("semantic").path("score").isNull()).isTrue();
        assertThat(first.path("match").path("skills").path("matchingSkills").path(0).asString()).isEqualTo(skill);
        assertThat(texts(first.path("reasons"))).contains("Compétences correspondantes : " + skill);
        assertThat(page.path("page").asInt()).isZero();
        assertThat(page.path("size").asInt()).isEqualTo(10);
    }

    @Test
    void feedWorksWithoutAProfile() throws Exception {
        String id = publish(skill);

        assertThat(feedIds(student)).contains(id);
    }

    @Test
    void feedLeavesOutAppliedOwnExpiredAndClosedOffers() throws Exception {
        String open = publish(skill);
        String applied = publish(skill);
        String expired = publish(skill);
        String closed = publish(skill);
        assertThat(feedIds(student)).contains(open, applied, expired, closed);

        assertThat(call("POST", "/opportunities/" + applied + "/apply", student, null).statusCode()).isEqualTo(201);
        Opportunity expiredOffer = opportunities.findById(UUID.fromString(expired)).orElseThrow();
        expiredOffer.setExpiresAt(Instant.now().minusSeconds(60));
        opportunities.save(expiredOffer);
        Opportunity closedOffer = opportunities.findById(UUID.fromString(closed)).orElseThrow();
        closedOffer.setClosedAt(Instant.now());
        opportunities.save(closedOffer);

        assertThat(feedIds(student)).contains(open).doesNotContain(applied, expired, closed);
        assertThat(feedIds(newUser("STUDENT"))).contains(open, applied);
        assertThat(feedIds(recruiter)).doesNotContain(open, applied);
    }

    @Test
    void feedPagesDoNotOverlap() throws Exception {
        addSkill(student, skill);
        List<String> published = List.of(publish(skill), publish(skill), publish(skill));

        JsonNode first = get(FEED + "?page=0&size=2", student);
        JsonNode second = get(FEED + "?page=1&size=2", student);

        assertThat(first.path("items")).hasSize(2);
        assertThat(first.path("hasNext").asBoolean()).isTrue();
        long total = first.path("totalElements").asLong();
        assertThat(total).isGreaterThanOrEqualTo(3);
        assertThat(first.path("totalPages").asLong()).isEqualTo((total + 1) / 2);
        List<String> top = new ArrayList<>(ids(first.path("items")));
        top.addAll(ids(second.path("items")));
        assertThat(top).doesNotHaveDuplicates();
        assertThat(top.subList(0, 3)).containsExactlyInAnyOrderElementsOf(published);

        JsonNode beyond = get(FEED + "?page=" + Integer.MAX_VALUE + "&size=50", student);
        assertThat(beyond.path("items")).isEmpty();
        assertThat(beyond.path("hasNext").asBoolean()).isFalse();
    }

    @Test
    void feedRejectsInvalidPagination() throws Exception {
        for (String query : List.of("page=-1", "size=0", "size=51", "page=abc")) {
            assertThat(call("GET", FEED + "?" + query, student, null).statusCode()).as(query).isEqualTo(400);
        }
        assertThat(call("GET", FEED + "?size=50", student, null).statusCode()).isEqualTo(200);
    }

    // --- Compatibilité avec une offre ---

    @Test
    void matchDetailsEachCriterion() throws Exception {
        addSkill(student, skill);
        add(student, "/profile/experiences",
                "{\"company\":\"ACME\",\"position\":\"Dev\",\"startDate\":\"2024-01\",\"endDate\":\"2024-03\"}");
        add(student, "/profile/education",
                "{\"institution\":\"ENSA\",\"degree\":\"Master\",\"startDate\":\"2020-09\",\"endDate\":\"2022-06\"}");
        String id = publish(skill + ", manquante", ",\"minExperienceMonths\":6,\"requiredEducationLevel\":\"MASTER\"");

        JsonNode match = get(FEED + "/" + id + "/match", student).path("match");

        assertThat(texts(match.path("skills").path("missingSkills"))).containsExactly("manquante");
        assertThat(match.path("skills").path("score").asDouble()).isEqualTo(50);
        // 2024-01 → 2024-03 : 91 jours, soit la moitié des 6 mois demandés
        assertThat(match.path("experience").path("totalExperienceDays").asLong()).isEqualTo(91);
        assertThat(match.path("experience").path("score").asDouble()).isBetween(50.0, 51.0);
        assertThat(match.path("education").path("score").asDouble()).isEqualTo(100);
        assertThat(match.path("mode").asString()).isEqualTo("RULE_BASED");
    }

    @Test
    void matchStaysAvailableAfterApplying() throws Exception {
        String id = publish(skill);
        call("POST", "/opportunities/" + id + "/apply", student, null);

        assertThat(get(FEED + "/" + id + "/match", student).path("opportunity").path("id").asString()).isEqualTo(id);
    }

    @Test
    void matchReflectsSavedPreferences() throws Exception {
        String id = publish(skill);
        assertThat(get(FEED + "/" + id + "/match", student).path("match").path("preferences").path("score").isNull())
                .isTrue();

        assertThat(call("PUT", "/preferences/me", student, preferences("\"Rabat\"", "\"STAGE\"")).statusCode())
                .isEqualTo(200);

        JsonNode result = get(FEED + "/" + id + "/match", student);
        assertThat(result.path("match").path("preferences").path("score").asDouble()).isEqualTo(100);
        assertThat(texts(result.path("reasons")))
                .contains("Correspond à votre localisation préférée", "Correspond au type d'emploi recherché");
    }

    // --- Offres similaires ---

    @Test
    void similarReturnsOffersSharingSkillsWithoutTheSource() throws Exception {
        String source = publish(skill);
        String same = publish(skill);
        String half = publish(skill + ", extra" + skill);
        String unrelated = publish("autre" + skill);

        JsonNode similar = get(FEED + "/" + source + "/similar", student);

        assertThat(ids(similar)).containsExactly(same, half).doesNotContain(source, unrelated);
        assertThat(similar.path(0).path("similarityScore").asDouble()).isEqualTo(100);
        assertThat(similar.path(1).path("similarityScore").asDouble()).isEqualTo(50);
        assertThat(similar.path(0).path("mode").asString()).isEqualTo("RULE_BASED");
        assertThat(similar.path(0).path("semanticScore").isNull()).isTrue();
    }

    @Test
    void similarLeavesOutAppliedOffers() throws Exception {
        String source = publish(skill);
        String applied = publish(skill);
        call("POST", "/opportunities/" + applied + "/apply", student, null);

        assertThat(get(FEED + "/" + source + "/similar", student)).isEmpty();
    }

    @Test
    void similarLimitIsKeptBetween1And20() throws Exception {
        String source = publish(skill);
        for (int i = 0; i < 21; i++) publish(skill);

        assertThat(get(FEED + "/" + source + "/similar", student)).hasSize(10);
        assertThat(get(FEED + "/" + source + "/similar?limit=0", student)).hasSize(1);
        assertThat(get(FEED + "/" + source + "/similar?limit=100", student)).hasSize(20);
    }

    // --- Relations suggérées ---

    @Test
    void connectionsSuggestMembersSharingSkills() throws Exception {
        addSkill(student, skill);
        TestUser peer = newUser("STUDENT");
        addSkill(peer, skill);
        addSkill(newUser("STUDENT"), "autre" + skill);

        JsonNode suggestions = get("/recommendations/connections", student);

        assertThat(suggestions).hasSize(1);
        assertThat(suggestions.path(0).path("userId").asString()).isEqualTo(peer.id());
        assertThat(suggestions.path(0).path("score").asDouble()).isEqualTo(100);
        assertThat(texts(suggestions.path(0).path("sharedSkills"))).containsExactly(skill);
        assertThat(suggestions.path(0).has("email")).isFalse();
    }

    @Test
    void connectionsLeaveOutMembersAlreadyContacted() throws Exception {
        addSkill(student, skill);
        TestUser peer = newUser("STUDENT");
        addSkill(peer, skill);

        assertThat(call("POST", "/connections/request", student, "{\"receiverId\":\"" + peer.id() + "\"}")
                .statusCode()).isEqualTo(201);

        assertThat(get("/recommendations/connections", student)).isEmpty();
        assertThat(get("/recommendations/connections", peer)).isEmpty();
    }

    @Test
    void connectionsAreEmptyWithoutAProfile() throws Exception {
        assertThat(get("/recommendations/connections", student)).isEmpty();
    }

    @Test
    void connectionsLimitIsKeptBetween1And20() throws Exception {
        addSkill(student, skill);
        for (int i = 0; i < 21; i++) addSkill(newUser("STUDENT"), skill);

        assertThat(get("/recommendations/connections", student)).hasSize(10);
        assertThat(get("/recommendations/connections?limit=-5", student)).hasSize(1);
        assertThat(get("/recommendations/connections?limit=100", student)).hasSize(20);
    }

    // --- Préférences ---

    @Test
    void preferencesAreEmptyThenSavedCleaned() throws Exception {
        JsonNode initial = get("/preferences/me", student);
        for (String field : List.of("preferredLocations", "preferredEmploymentTypes", "preferredWorkArrangements",
                "targetRoles", "areasOfInterest")) {
            assertThat(initial.path(field).isArray()).as(field).isTrue();
            assertThat(initial.path(field)).as(field).isEmpty();
        }

        var saved = call("PUT", "/preferences/me", student, preferences("\" Rabat \",\"Rabat\",\"Tanger\"", "\"STAGE\""));

        assertThat(saved.statusCode()).isEqualTo(200);
        assertThat(texts(json(saved).path("preferredLocations"))).containsExactly("Rabat", "Tanger");
        assertThat(get("/preferences/me", student)).isEqualTo(json(saved));
        assertThat(get("/preferences/me", newUser("STUDENT")).path("preferredLocations")).isEmpty();
    }

    @Test
    void preferencesAreReplacedByTheNextSave() throws Exception {
        call("PUT", "/preferences/me", student, preferences("\"Rabat\"", "\"STAGE\""));
        call("PUT", "/preferences/me", student, preferences("", "\"CDI\""));

        JsonNode current = get("/preferences/me", student);

        assertThat(current.path("preferredLocations")).isEmpty();
        assertThat(texts(current.path("preferredEmploymentTypes"))).containsExactly("CDI");
    }

    @Test
    void invalidPreferencesReturn400() throws Exception {
        for (String body : List.of("{}", preferences("\" \"", ""), preferences("", "\"CDD\""),
                preferences("", "").replace("\"HYBRID\"", "\"MOON\""))) {
            assertThat(call("PUT", "/preferences/me", student, body).statusCode()).as(body).isEqualTo(400);
        }
    }

    // --- Accès ---

    @Test
    void everyRouteRequiresAToken() throws Exception {
        String id = publish(skill);
        for (String path : List.of(FEED, FEED + "/" + id + "/match", FEED + "/" + id + "/similar",
                "/recommendations/connections", "/preferences/me")) {
            assertThat(call("GET", path, null, null).statusCode()).as(path).isEqualTo(401);
        }
        assertThat(call("PUT", "/preferences/me", null, preferences("", "")).statusCode()).isEqualTo(401);
    }

    @Test
    void unknownOfferReturns404() throws Exception {
        for (String route : List.of("/match", "/similar")) {
            assertThat(call("GET", FEED + "/" + UUID.randomUUID() + route, student, null).statusCode()).as(route)
                    .isEqualTo(404);
            assertThat(call("GET", FEED + "/pas-un-uuid" + route, student, null).statusCode()).as(route)
                    .isEqualTo(400);
        }
    }

    private JsonNode get(String path, TestUser user) throws Exception {
        var response = call("GET", path, user, null);
        assertThat(response.statusCode()).as(path).isEqualTo(200);
        return json(response);
    }

    private String publish(String requiredSkills) throws Exception {
        return publish(requiredSkills, "");
    }

    private String publish(String requiredSkills, String extraFields) throws Exception {
        String body = VALID_OPPORTUNITY.strip().replaceAll("}$", "")
                + ",\"requiredSkills\":\"" + requiredSkills + "\"" + extraFields + "}";
        var response = call("POST", "/opportunities", recruiter, body);
        assertThat(response.statusCode()).isEqualTo(201);
        return json(response).path("id").asString();
    }

    private void addSkill(TestUser user, String name) throws Exception {
        add(user, "/profile/skills", "{\"name\":\"" + name + "\"}");
    }

    private void add(TestUser user, String path, String body) throws Exception {
        assertThat(call("POST", path, user, body).statusCode()).isEqualTo(200);
    }

    private static String preferences(String locations, String employmentTypes) {
        return """
                {"preferredLocations":[%s],"preferredEmploymentTypes":[%s],"preferredWorkArrangements":["HYBRID"],
                 "targetRoles":[],"areasOfInterest":[]}
                """.formatted(locations, employmentTypes);
    }

    /** Parcourt toutes les pages. */
    private List<String> feedIds(TestUser user) throws Exception {
        List<String> ids = new ArrayList<>();
        JsonNode page;
        int number = 0;
        do {
            page = get(FEED + "?size=50&page=" + number++, user);
            ids.addAll(ids(page.path("items")));
        } while (page.path("hasNext").asBoolean());
        assertThat(ids).hasSize(page.path("totalElements").asInt());
        return ids;
    }

    private static List<String> ids(JsonNode items) {
        return items.valueStream().map(item -> item.path("opportunity").path("id").asString()).toList();
    }

    private static List<String> texts(JsonNode array) {
        return array.valueStream().map(JsonNode::asString).toList();
    }
}
