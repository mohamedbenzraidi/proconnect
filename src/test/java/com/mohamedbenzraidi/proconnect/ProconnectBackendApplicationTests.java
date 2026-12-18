package com.mohamedbenzraidi.proconnect;

import com.jayway.jsonpath.JsonPath;
import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;
import com.mohamedbenzraidi.proconnect.ai.AiClient;
import com.mohamedbenzraidi.proconnect.common.seed.SeedDataService;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.util.List;
import java.util.UUID;
import com.mohamedbenzraidi.proconnect.opportunity.Opportunity;
import com.mohamedbenzraidi.proconnect.opportunity.OpportunityRepository;
import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.profile.ProfileRepository;
import com.mohamedbenzraidi.proconnect.recommendation.scoring.WeightedRecommendationScorer;
import com.mohamedbenzraidi.proconnect.recommendation.service.OpportunityRecommendationService;
import com.mohamedbenzraidi.proconnect.user.User;
import com.mohamedbenzraidi.proconnect.user.UserRepository;
import org.springframework.transaction.annotation.Transactional;
import java.time.Instant;
import java.util.concurrent.CyclicBarrier;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "PROCONNECT_QA_DB_URL",
        matches = "jdbc:postgresql://127\\.0\\.0\\.1:55432/proconnect_qa")
@ActiveProfiles("dev")
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT, properties = {
        "server.address=127.0.0.1",
        "spring.docker.compose.enabled=false",
        "spring.datasource.url=${PROCONNECT_QA_DB_URL}",
        "spring.datasource.username=proconnect_qa",
        "spring.datasource.password=qa-local-only",
        "app.seed.password=qa-demo-password",
        "JWT_SECRET=AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=",
        "gemini.api.key=test-only",
        "gemini.model=test-only"
})
class ProconnectBackendApplicationTests {
    @TestConfiguration(proxyBeanMethods = false)
    @RestController
    static class ErrorDispatchProbe {
        @GetMapping("/api/v1/qa/server-error")
        public void failRequest() {
            throw new IllegalStateException("QA internal failure marker");
        }
    }

    @LocalServerPort int port;
    @Autowired JdbcTemplate jdbc;
    @Autowired SeedDataService seedData;
    @MockitoBean FirebaseApp firebaseApp;
    @MockitoBean FirebaseMessaging firebaseMessaging;
    @MockitoBean AiClient aiClient;

    @Test
    void startsHttpServerAndReadsSeededOpportunityList() throws Exception {
        assertEquals(1, jdbc.queryForObject("select 1", Integer.class));
        var request = HttpRequest.newBuilder(URI.create("http://127.0.0.1:" + port + "/api/v1/opportunities"))
                .GET().build();
        try (var client = HttpClient.newHttpClient()) {
            var response = client.send(request, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
            assertTrue(response.body().contains("\"title\""));
        }
    }

    @Test
    void seededStudentCanLoginAndReadTheirData() throws Exception {
        var login = HttpRequest.newBuilder(uri("/api/v1/auth/login"))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString("""
                        {"email":"adam@proconnect.example","password":"qa-demo-password"}
                        """))
                .build();
        try (var client = HttpClient.newHttpClient()) {
            var response = client.send(login, HttpResponse.BodyHandlers.ofString());
            assertEquals(200, response.statusCode());
            String token = JsonPath.read(response.body(), "$.token");
            assertFalse(token.isBlank());
            for (String path : List.of("/api/v1/profile/me", "/api/v1/users/search?query=Sara",
                    "/api/v1/connections", "/api/v1/opportunities/my-applications", "/api/v1/conversations")) {
                var request = HttpRequest.newBuilder(uri(path))
                        .header("Authorization", "Bearer " + token)
                        .GET().build();
                var result = client.send(request, HttpResponse.BodyHandlers.ofString());
                assertEquals(200, result.statusCode(), path);
                assertFalse(result.body().isBlank(), path);
                assertNotEquals("[]", result.body(), path);
            }
        }
    }

    @Test
    void newStudentCanConnectSendMessageAndApplyToRecruiterOpportunity() throws Exception {
        try (var client = HttpClient.newHttpClient()) {
            String registration = call(client, "POST", "/auth/register", null, """
                    {"firstName":"QA","lastName":"Student","email":"qa-%s@example.test",
                     "password":"qa-test-password","role":"STUDENT"}
                    """.formatted(UUID.randomUUID()), 201);
            String studentToken = JsonPath.read(registration, "$.token");
            String recruiter = call(client, "POST", "/auth/register", null, """
                    {"firstName":"QA","lastName":"Recruiter","email":"qa-%s@example.test",
                     "password":"qa-test-password","role":"RECRUITER"}
                    """.formatted(UUID.randomUUID()), 201);
            String recruiterToken = JsonPath.read(recruiter, "$.token");
            String recruiterId = JsonPath.read(recruiter, "$.userId");
            String studentId = JsonPath.read(registration, "$.userId");
            call(client, "POST", "/connections/request", studentToken,
                    """
                    {"receiverId":"%s"}
                    """.formatted(studentId), 400);
            call(client, "POST", "/connections/request", studentToken,
                    """
                    {"receiverId":"%s"}
                    """.formatted(UUID.randomUUID()), 404);
            String connection = call(client, "POST", "/connections/request", studentToken,
                    """
                    {"receiverId":"%s"}
                    """.formatted(recruiterId), 201);
            assertEquals("PENDING", JsonPath.<String>read(connection, "$.status"));
            call(client, "POST", "/connections/request", recruiterToken,
                    """
                    {"receiverId":"%s"}
                    """.formatted(studentId), 409);
            String connectionId = JsonPath.read(connection, "$.id");
            String accepted = call(client, "POST", "/connections/" + connectionId + "/accept",
                    recruiterToken, null, 200);
            assertEquals("ACCEPTED", JsonPath.<String>read(accepted, "$.status"));

            String message = call(client, "POST", "/messages", studentToken,
                    """
                    {"recipientId":"%s","content":"Hello from the QA test"}
                    """.formatted(recruiterId), 201);
            String conversationId = JsonPath.read(message, "$.conversationId");
            String history = call(client, "GET", "/conversations/" + conversationId + "/messages",
                    recruiterToken, null, 200);
            assertEquals("Hello from the QA test", JsonPath.<String>read(history, "$[0].content"));
            assertEquals(Boolean.TRUE, JsonPath.<Boolean>read(history, "$[0].read"));
            call(client, "DELETE", "/connections/" + connectionId, studentToken, null, 204);

            String opportunity = call(client, "POST", "/opportunities", recruiterToken, """
                    {"title":"QA internship","organization":"Test Lab","description":"Academic test",
                     "location":"Remote","employmentType":"STAGE","requiredSkills":"Java"}
                    """, 201);
            String opportunityId = JsonPath.read(opportunity, "$.id");
            String application = call(client, "POST", "/opportunities/" + opportunityId + "/apply",
                    studentToken, null, 201);
            assertEquals("PENDING", JsonPath.<String>read(application, "$.status"));
            call(client, "POST", "/opportunities/" + opportunityId + "/apply", studentToken, null, 409);
            call(client, "GET", "/opportunities/" + opportunityId + "/applications", recruiterToken, null, 200);
            String applicationId = JsonPath.read(application, "$.id");
            String updated = call(client, "PATCH", "/opportunities/applications/" + applicationId + "/status",
                    recruiterToken, """
                    {"status":"ACCEPTED"}
                    """, 200);
            assertEquals("ACCEPTED", JsonPath.<String>read(updated, "$.status"));
        }
    }

    @Test
    void rerunningSeederDoesNotDuplicateRows() {
        var before = counts();
        assertTrue(before.stream().allMatch(count -> count > 0), "Startup should seed every tested table");
        seedData.seed();
        assertEquals(before, counts());
    }

    private static final String RECS = "/recommendations/opportunities";
    private static final String PREF = "/preferences/me";
    private static final String OLD_PREF = "/prefrences/me";
    private static final String BODY = """
            {"preferredLocations":[" Casa ","Casa"],"preferredEmploymentTypes":["CDI"],
             "preferredWorkArrangements":["HYBRID","HYBRID"],"targetRoles":["Java"],
             "areasOfInterest":["Java"]}
            """;
    @Autowired OpportunityRepository jobs;
    @Autowired ProfileRepository profiles;
    @Autowired UserRepository users;
    @Autowired WeightedRecommendationScorer scorer;
    @Autowired OpportunityRecommendationService recommendations;
    @Autowired jakarta.persistence.EntityManagerFactory emf;

    private String register(HttpClient client, String role) throws Exception {
        return call(client, "POST", "/auth/register", null, """
                {"firstName":"QA","lastName":"Audit","email":"%s@example.test",
                 "role":"%s","password":"qa-test-password"}
                """.formatted(UUID.randomUUID(), role), 201);
    }

    private String token(String registration) {
        return JsonPath.read(registration, "$.token");
    }

    private UUID job(String title) {
        return jdbc.queryForObject("select id from opportunities where title=?", UUID.class, title);
    }

    @Test
    void documentedRoutesWithLegacyData() throws Exception {
        try (var c = HttpClient.newHttpClient()) {
            String jwt = token(register(c,"STUDENT"));
            String match = RECS + "/" + job("Java Backend Internship") + "/match";
            assertAll(
                    () -> call(c,"GET",PREF,jwt,null,200),
                    () -> call(c,"PUT",PREF,jwt,BODY,200),
                    () -> call(c,"GET",RECS+"?page=0&size=10",jwt,null,200),
                    () -> call(c,"GET",match,jwt,null,200));
        }
    }

    @Test
    void authAndBadInputs() throws Exception {
        try (var c = HttpClient.newHttpClient()) {
            String jwt = token(register(c,"STUDENT"));
            for (String path : List.of(PREF,OLD_PREF,RECS,RECS+"/"+UUID.randomUUID()+"/match"))
                call(c,"GET",path,null,null,401);
            for (String path : List.of(PREF,OLD_PREF))
                call(c,"PUT",path,null,BODY,401);
            call(c,"GET",RECS,"bad.jwt.token",null,401);
            for (String query : List.of("?page=-1","?size=0","?size=51"))
                call(c,"GET",RECS+query,jwt,null,400);
            call(c,"GET",RECS+"/"+UUID.randomUUID()+"/match",jwt,null,404);
            call(c,"PUT",PREF,jwt,"{}",400);
            call(c,"PUT",PREF,jwt,BODY.replace("CDI","OTHER"),400);
            assertAll(
                    () -> assertBadRequest(call(c,"GET",RECS+"/bad-id/match",jwt,null,400), "id"),
                    () -> assertBadRequest(call(c,"GET",RECS+"?page=bad",jwt,null,400), "page"),
                    () -> assertBadRequest(call(c,"PUT",PREF,jwt,BODY.replace("HYBRID","OTHER"),400), null),
                    () -> assertBadRequest(call(c,"PUT",PREF,jwt,"{",400), null));
        }
    }

    @Test
    void preferenceRoundTripAndIsolation() throws Exception {
        try (var c = HttpClient.newHttpClient()) {
            String a = register(c,"STUDENT"), b = register(c,"STUDENT");
            String id = JsonPath.read(a,"$.userId");
            String other = JsonPath.read(b,"$.userId");
            String empty = call(c,"GET",PREF,token(b),null,200);
            for (String role : List.of("Java","Python")) {
                String saved = call(c,"PUT",PREF+"?userId="+other,token(a),BODY.replace("Java",role),200);
                assertEquals(saved,call(c,"GET",PREF,token(a),null,200));
                assertEquals(List.of("Casa"),JsonPath.read(saved,"$.preferredLocations"));
                assertEquals(List.of("HYBRID"),JsonPath.read(saved,"$.preferredWorkArrangements"));
                assertEquals(List.of(role),JsonPath.read(saved,"$.targetRoles"));
                assertEquals(empty,call(c,"GET",PREF+"?userId="+id,token(b),null,200));
            }
            assertEquals(1,jdbc.queryForObject("select count(*) from career_preferences where user_id=?",
                    Integer.class, UUID.fromString(id)));
            assertEquals("Python",jdbc.queryForObject(
                    "select target_roles->>0 from career_preferences where user_id=?",String.class,UUID.fromString(id)));
            assertThrows(org.springframework.dao.DuplicateKeyException.class, () -> jdbc.update(
                    "insert into career_preferences(id,user_id) values (?,?)", UUID.randomUUID(), UUID.fromString(id)));
        }
    }

    private double matchScore(HttpClient c, String jwt, String id) throws Exception {
        String body = call(c,"GET",RECS+"/"+id+"/match",jwt,null,200);
        double score = JsonPath.<Number>read(body,"$.match.score").doubleValue();
        System.out.println("QA match " + score);
        return score;
    }

    @Test
    void enrichedOpportunityAndLiveChanges() throws Exception {
        try (var c = HttpClient.newHttpClient()) {
            String s = token(register(c,"STUDENT")), r = token(register(c,"RECRUITER"));
            String body = """
                    {"title":"Java","organization":"QA","description":"Java","location":"Casablanca",
                     "employmentType":"CDI","workArrangement":"HYBRID","requiredSkills":"Java",
                     "preferredSkills":"Go","requiredEducationLevel":"MASTER","requiredFieldOfStudy":"AI",
                     "minExperienceMonths":3,"expiresAt":"2099-01-01T00:00:00Z"}
                    """;
            call(c,"POST","/opportunities",r,body.replace(":3,",":-1,"),400);
            call(c,"POST","/opportunities",r,body.replace("2099","2001"),400);
            String created = call(c,"POST","/opportunities",r,body,201);
            String id = JsonPath.read(created,"$.id");
            String path = "/opportunities/"+id;
            assertEquals(0,matchScore(c,s,id));
            call(c,"POST","/profile/skills",s,"{\"name\":\"Java\"}",200);
            assertEquals(4000d/65,matchScore(c,s,id),1e-8);
            call(c,"PUT",PREF,s,BODY,200);
            assertEquals(5000d/75,matchScore(c,s,id),1e-8);
            call(c,"POST",path+"/apply",r,null,400);
            call(c,"POST",path+"/apply",s,null,201);
            call(c,"GET",path+"/applications",s,null,403);
            call(c,"GET",RECS+"/"+id+"/match",s,null,200);
            jdbc.update("update opportunities set expires_at=now()-interval '1 day' where id=?", UUID.fromString(id));
            call(c,"POST",path+"/apply",token(register(c,"STUDENT")),null,409);
            jdbc.update("update opportunities set expires_at=null,closed_at=now() where id=?", UUID.fromString(id));
            call(c,"POST",path+"/apply",token(register(c,"STUDENT")),null,409);
            call(c,"GET",RECS+"/"+id+"/match",s,null,200);
            call(c,"POST","/opportunities",s,body,403);
        }
    }

    private User seeded(String name) {
        return users.findByEmail(name+"@proconnect.example").orElseThrow();
    }

    @Test
    void seededQualityBeforeExplanations() {
        var seedJobs = jobs.findAll().stream().filter(j -> List.of("Atlas Digital Lab",
                "Cedar Software Studio","Northshore Data Lab").contains(j.getOrganization())).toList();
        assertEquals(9,seedJobs.size());
        var names = List.of("adam","sara","salma","mehdi","lina","nour");
        var targets = List.of("Java Backend","React Frontend","Machine Learning","Cloud and DevOps",
                "Android Developer","Application Security");
        for (String name : names) {
            var user = seeded(name);
            var profile = profiles.findByUserEmail(user.getEmail()).orElseThrow();
            var eligible = jobs.findEligibleOpportunities(user.getId(), Instant.now());
            var ids = eligible.stream().map(Opportunity::getId).toList();
            for (var j : seedJobs) {
                var result = scorer.score(profile,null,OpportunityDto.fromEntity(j));
                boolean available = ids.contains(j.getId());
                System.out.printf("QA seed %s %s %.2f %b%n",name,j.getTitle(),result.score(),available);
                assertEquals(4000d/75,result.coveragePercentage(),1e-8);
                if (j.getTitle().startsWith(targets.get(names.indexOf(name)))) {
                    assertEquals(100,result.score());
                    assertFalse(available);
                }
            }
        }
    }

    @Test
    @Transactional
    void eligibilityBoundaryAndOwnership() {
        Instant now = Instant.parse("2030-01-01T00:00:00Z");
        UUID backend = job("Java Backend Internship");
        UUID cloud = job("Cloud and DevOps Internship");
        UUID mobile = job("Android Developer Internship");
        UUID ai = job("Machine Learning Internship");
        jdbc.update("update opportunities set expires_at=? where id=?", java.sql.Timestamp.from(now),backend);
        jdbc.update("update opportunities set closed_at=now() where id=?",cloud);
        jdbc.update("update opportunities set expires_at=? where id=?", java.sql.Timestamp.from(now.plusSeconds(1)),mobile);
        var ids = jobs.findEligibleOpportunities(seeded("sara").getId(),now).stream().map(Opportunity::getId).toList();
        assertFalse(ids.contains(backend));
        assertFalse(ids.contains(cloud));
        assertTrue(ids.contains(mobile));
        assertTrue(ids.contains(ai));
        assertFalse(ids.contains(job("React Frontend Internship")));
        assertFalse(jobs.findEligibleOpportunities(seeded("imane").getId(),now)
                .stream().anyMatch(j -> j.getId().equals(mobile)));
    }

    @Test
    @Transactional
    void rankedPagesAndStatementCount() {
        // Only the opt-in disposable database. All mutations roll back.
        jdbc.update("update opportunities set closed_at=now()");
        var user = seeded("hamza");
        var owner = seeded("youssef");
        var fixtures = new java.util.ArrayList<Opportunity>();
        for (int i=0; i<5; i++) {
            var j = new Opportunity("Rank "+i,"QA","Test","Casa","CDI",
                    i == 0 ? "Go" : i == 1 ? null : "Java", owner);
            j.setMinExperienceMonths(0);
            j.setCreatedAt(Instant.parse("2026-01-01T00:00:00Z").plusSeconds(i < 3 ? i : 3));
            fixtures.add(jobs.save(j));
        }
        jobs.flush();
        var stats = emf.unwrap(org.hibernate.SessionFactory.class).getStatistics();
        boolean enabled = stats.isStatisticsEnabled();
        stats.setStatisticsEnabled(true);
        try {
            long before = stats.getPrepareStatementCount();
            var page = recommendations.getRecommendations(user,0,2);
            long count = stats.getPrepareStatementCount()-before;
            System.out.println("QA statements for five jobs: "+count);
            assertEquals(3,count);
            assertEquals(3,page.totalPages());
            assertTrue(page.hasNext());
            var tied = fixtures.subList(3,5).stream().map(Opportunity::getId).sorted().toList();
            assertEquals(tied,page.items().stream().map(i -> i.opportunity().id()).toList());
            var all = recommendations.getRecommendations(user,0,50);
            assertEquals(List.of(2,1,0).stream().map(i -> fixtures.get(i).getId()).toList(),
                    all.items().subList(2,5).stream().map(i -> i.opportunity().id()).toList());
            assertEquals(all.items().subList(2,4),recommendations.getRecommendations(user,1,2).items());
            assertFalse(recommendations.getRecommendations(user,2,2).hasNext());
            assertTrue(recommendations.getRecommendations(user,Integer.MAX_VALUE,50).items().isEmpty());
        } finally {
            stats.setStatisticsEnabled(enabled);
        }
    }

    @Test
    void httpPageAgreesWithDetailWhenOnlyEnrichedJobsRemain() throws Exception {
        try (var c = HttpClient.newHttpClient()) {
            String student = register(c,"STUDENT");
            String jwt = token(student);
            UUID id = UUID.fromString(JsonPath.read(student,"$.userId"));
            // Exclude prior fixtures for this new account without rewriting seed data.
            for (var j : jobs.findEligibleOpportunities(id, Instant.now())) {
                call(c,"POST","/opportunities/"+j.getId()+"/apply",jwt,null,201);
            }
            String recruiter = token(register(c,"RECRUITER"));
            for (String skill : List.of("Java","Go")) {
                call(c,"POST","/opportunities",recruiter, """
                        {"title":"Rank","organization":"QA","description":"QA","location":"Casa",
                         "employmentType":"CDI","minExperienceMonths":0,"requiredSkills":"%s"}
                        """.formatted(skill),201);
            }
            call(c,"POST","/profile/skills",jwt,"{\"name\":\"Java\"}",200);
            String page = call(c,"GET",RECS+"?page=0&size=1",jwt,null,200);
            assertEquals(2,JsonPath.<Integer>read(page,"$.totalElements"));
            assertTrue(JsonPath.<Boolean>read(page,"$.hasNext"));
            assertEquals("Java",JsonPath.read(page,"$.items[0].opportunity.requiredSkills"));
            String first = JsonPath.read(page,"$.items[0].opportunity.id");
            String detail = call(c,"GET",RECS+"/"+first+"/match",jwt,null,200);
            assertEquals(JsonPath.<Object>read(detail,"$"),JsonPath.<Object>read(page,"$.items[0]"));
            String next = call(c,"GET",RECS+"?page=1&size=1",jwt,null,200);
            assertFalse(JsonPath.<Boolean>read(next,"$.hasNext"));
            assertEquals(1500d/55,JsonPath.<Number>read(next,"$.items[0].match.score").doubleValue(),1e-8);
            String beyond = call(c,"GET",RECS+"?page=2147483647&size=50",jwt,null,200);
            assertEquals(List.of(),JsonPath.read(beyond,"$.items"));
        }
    }

    private void assertBadRequest(String body, String parameter) {
        assertEquals(400, JsonPath.<Integer>read(body, "$.status"));
        assertFalse(JsonPath.<String>read(body, "$.message").isBlank());
        assertNotNull(JsonPath.read(body, "$.timestamp"));
        if (parameter != null) {
            assertFalse(JsonPath.<String>read(body, "$.fieldErrors." + parameter).isBlank());
        }
        assertFalse(body.contains("Exception"));
    }

    @Test
    void errorDispatchPreservesStatusWithoutExposingProtectedRoutes() throws Exception {
        try (var c = HttpClient.newHttpClient()) {
            var direct = HttpRequest.newBuilder(uri("/error")).GET().build();
            assertEquals(401, c.send(direct, HttpResponse.BodyHandlers.discarding()).statusCode());
            call(c, "GET", "/qa/server-error", null, null, 401);
            String jwt = token(register(c, "STUDENT"));
            call(c, "GET", OLD_PREF, jwt, null, 404);
            call(c, "PUT", OLD_PREF, jwt, BODY, 404);
            String failure = call(c, "GET", "/qa/server-error", jwt, null, 500);
            assertEquals(500, JsonPath.<Integer>read(failure, "$.status"));
            assertFalse(failure.contains("QA internal failure marker"));
            assertFalse(failure.contains("IllegalStateException"));
        }
    }

    @Test
    void concurrentFirstReplacementsPersistOneCompleteRequest() throws Exception {
        try (var c = HttpClient.newHttpClient(); var pool = Executors.newFixedThreadPool(2)) {
            String registration = register(c, "STUDENT");
            String jwt = token(registration);
            UUID id = UUID.fromString(JsonPath.read(registration, "$.userId"));
            var start = new CyclicBarrier(2);
            var writes = List.of("Java", "Python").stream().map(role -> pool.submit(() -> {
                start.await(10, TimeUnit.SECONDS);
                String result = call(c, "PUT", PREF, jwt, BODY.replace("Java", role), 200);
                assertEquals(List.of(role), JsonPath.read(result, "$.targetRoles"));
                assertEquals(List.of(role), JsonPath.read(result, "$.areasOfInterest"));
                return result;
            })).toList();
            var responses = List.of(writes.getFirst().get(20, TimeUnit.SECONDS),
                    writes.getLast().get(20, TimeUnit.SECONDS));
            assertTrue(responses.contains(call(c, "GET", PREF, jwt, null, 200)));
            assertEquals(1, jdbc.queryForObject("select count(*) from career_preferences where user_id=?",
                    Integer.class, id));
        }
    }

    @Test
    @Transactional
    void mixedFeedKeepsUnscoredJobsLastAcrossPages() {
        jdbc.update("update opportunities set closed_at=now()");
        var user = seeded("hamza");
        var owner = seeded("youssef");
        var legacy = jobs.save(new Opportunity("Legacy","QA","Test","Casa","CDI","Java",owner));
        var empty = jobs.save(new Opportunity("Empty","QA","Test","Casa","CDI",null,owner));
        var enriched = new Opportunity("Enriched","QA","Test","Casa","CDI","Java",owner);
        enriched.setMinExperienceMonths(0);
        jobs.saveAndFlush(enriched);
        var all = recommendations.getRecommendations(user, 0, 10).items();
        assertEquals(List.of(enriched.getId(), legacy.getId(), empty.getId()),
                all.stream().map(i -> i.opportunity().id()).toList());
        assertEquals(100d, all.get(1).match().score());
        assertEquals(4000d / 75, all.get(1).match().coveragePercentage(), 1e-9);
        assertNull(all.get(1).match().experience().score());
        assertNull(all.getLast().match().score());
        assertEquals(0d, all.getLast().match().coveragePercentage());
        assertTrue(all.getLast().reasons().getFirst().contains("insuffisantes"));
        for (int page = 0; page < all.size(); page++) {
            assertEquals(List.of(all.get(page)), recommendations.getRecommendations(user, page, 1).items());
        }
    }

    private List<Long> counts() {
        return jdbc.queryForList("""
                select count(*) from users
                union all select count(*) from profiles
                union all select count(*) from opportunities
                union all select count(*) from connections
                union all select count(*) from applications
                union all select count(*) from conversations
                union all select count(*) from messages
                """, Long.class);
    }

    private URI uri(String path) {
        return URI.create("http://127.0.0.1:" + port + path);
    }

    private String call(HttpClient client, String method, String path, String token, String body, int status)
            throws IOException, InterruptedException {
        var request = HttpRequest.newBuilder(uri("/api/v1" + path));
        if (token != null) {
            request.header("Authorization", "Bearer " + token);
        }
        if (body != null) {
            request.header("Content-Type", "application/json");
        }
        request.method(method, body == null ? HttpRequest.BodyPublishers.noBody()
                : HttpRequest.BodyPublishers.ofString(body));
        var response = client.send(request.build(), HttpResponse.BodyHandlers.ofString());
        System.out.printf("QA HTTP %s %s %d%n", method, path, response.statusCode());
        assertEquals(status, response.statusCode(), method + " " + path);
        return response.body();
    }
}
