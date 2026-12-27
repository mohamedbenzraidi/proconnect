package com.mohamedbenzraidi.proconnect;

import com.google.firebase.FirebaseApp;
import com.google.firebase.messaging.FirebaseMessaging;
import com.mohamedbenzraidi.proconnect.ai.AiClient;
import com.mohamedbenzraidi.proconnect.opportunity.OpportunityService;
import com.mohamedbenzraidi.proconnect.opportunity.dto.CreateOpportunityRequest;
import com.mohamedbenzraidi.proconnect.profile.ProfileRepository;
import com.mohamedbenzraidi.proconnect.profile.ProfileService;
import com.mohamedbenzraidi.proconnect.profile.dto.SkillDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.*;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.*;
import com.mohamedbenzraidi.proconnect.recommendation.event.EmbeddingRefreshEvent;
import com.mohamedbenzraidi.proconnect.recommendation.repository.OpportunityEmbeddingRepository;
import com.mohamedbenzraidi.proconnect.recommendation.repository.ProfileEmbeddingRepository;
import com.mohamedbenzraidi.proconnect.recommendation.service.*;
import com.mohamedbenzraidi.proconnect.user.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.concurrent.ThreadPoolTaskExecutor;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;
import java.util.concurrent.*;

import static com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingRefreshResult.*;
import static com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingTarget.*;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "PROCONNECT_QA_DB_URL",
        matches = "jdbc:postgresql://127\\.0\\.0\\.1:55432/proconnect_qa")
@ActiveProfiles("dev")
@SpringBootTest(properties = {
        "spring.docker.compose.enabled=false",
        "spring.jpa.properties.hibernate.dialect=org.hibernate.dialect.PostgreSQLDialect",
        "spring.datasource.url=jdbc:postgresql://127.0.0.1:55432/proconnect_qa",
        "spring.datasource.username=proconnect_qa", "spring.datasource.password=qa-local-only",
        "app.seed.password=qa-demo-password",
        "JWT_SECRET=AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8=",
        "gemini.api.key=test-only", "gemini.model=test-only", "firebase.credentials.path=unused",
        "recommendation.embedding.enabled=true", "recommendation.embedding.backfill.enabled=true"
})
class HybridDatabaseTests {
    @TestConfiguration(proxyBeanMethods = false)
    static class StubConfig {
        @Bean @Primary
        StubProvider stubProvider() { return new StubProvider(); }
    }

    static float[] vector(float x, float y) {
        float[] v = new float[768];
        v[0] = x;
        v[1] = y;
        return v;
    }

    static class StubProvider implements EmbeddingClient {
        final List<String> requests = new CopyOnWriteArrayList<>();
        public int getDimensions() { return 768; }
        public String getModel() { return "qa-model"; }
        public float[] generateEmbedding(String text) {
            requests.add(Thread.currentThread().getName() + ":" + text);
            return text.startsWith("Title: angle") ? vector(3, 4) : vector(1, 0);
        }
    }

    @MockitoBean FirebaseApp firebaseApp;
    @MockitoBean FirebaseMessaging messaging;
    @MockitoBean AiClient ai;
    @Autowired StubProvider provider;
    @Autowired @Qualifier("embeddingExecutor") ThreadPoolTaskExecutor executor;
    @Autowired JdbcTemplate jdbc;
    @Autowired UserRepository users;
    @Autowired ProfileService profiles;
    @Autowired ProfileRepository profileRepo;
    @Autowired CareerPreferenceService preferences;
    @Autowired OpportunityService jobs;
    @Autowired OpportunityRecommendationService feed;
    @Autowired SimilarOpportunityService similar;
    @Autowired EmbeddingService refresh;
    @Autowired EmbeddingPersistenceService persistence;
    @Autowired OpportunityEmbeddingRepository jobVectors;
    @Autowired ProfileEmbeddingRepository profileVectors;
    @Autowired TransactionTemplate tx;
    @Autowired jakarta.persistence.EntityManager entityManager;
    @Autowired ApplicationEventPublisher publisher;
    @Autowired EmbeddingBackfill backfill;
    User student, recruiter;
    String skill;

    // Wait for previously submitted work on the single FIFO worker.
    void drain() throws Exception {
        executor.submit(() -> {}).get(15, TimeUnit.SECONDS);
    }

    @BeforeEach
    void prepare() throws Exception {
        drain();
        provider.requests.clear();
        student = account(Role.STUDENT);
        recruiter = account(Role.RECRUITER);
        skill = "qa" + UUID.randomUUID();
    }

    User account(Role role) {
        return users.save(new User("Test", "Hybrid", UUID.randomUUID()+"@example.test", role, "unused"));
    }

    UUID create(String title, String skills) {
        return jobs.create(new CreateOpportunityRequest(title, "Hybrid QA", "Test", "Casa", "CDI", skills),
                recruiter.getEmail()).id();
    }

    UUID addSkill() {
        return UUID.fromString(profiles.addSkill(student.getEmail(), new SkillDto(null, skill)).id());
    }

    @Test
    void committedEventsPersistVectorsAndReadsUseOnlyStoredData() throws Exception {
        UUID profile = addSkill();
        UUID job = create("Angle", skill);
        drain();
        assertEquals(2, provider.requests.size());
        assertTrue(provider.requests.stream().allMatch(n -> n.startsWith("embedding-")));
        assertArrayEquals(vector(1,0), profileVectors.findById(profile).orElseThrow().getEmbedding());
        assertArrayEquals(vector(3,4), jobVectors.findById(job).orElseThrow().getEmbedding());
        var result = feed.getMatch(student, job);
        assertEquals(RecommendationMode.HYBRID, result.match().mode());
        assertEquals(60, result.match().semantic().score(), 1e-5);
        assertEquals(5500d/65, result.match().score(), 1e-5);
        assertEquals(result, feed.getRecommendations(student, 0, 50).items().stream()
                .filter(i -> i.opportunity().id().equals(job)).findFirst().orElseThrow());
        similar.getSimilar(student, job, 10);
        assertEquals(2, provider.requests.size());
    }

    @Test
    void preferencesAndProfileChangesInvalidatePreviousText() throws Exception {
        UUID profile = addSkill();
        drain();
        String initial = profileVectors.findById(profile).orElseThrow().getContentHash();
        preferences.updatePreferences(student, new CareerPreferenceRequest(List.of(), List.of(), List.of(),
                List.of("Platform Engineer"), List.of()));
        drain();
        assertNotEquals(initial, profileVectors.findById(profile).orElseThrow().getContentHash());
        assertTrue(provider.requests.getLast().contains("platform engineer"));
        profiles.addSkill(student.getEmail(), new SkillDto(null, "K8s"));
        drain();
        assertEquals(3, provider.requests.size());
        assertTrue(provider.requests.getLast().contains("kubernetes"));
        UUID job = create("Platform Engineer", skill);
        drain();
        var result = feed.getMatch(student, job);
        assertEquals(RecommendationMode.HYBRID, result.match().mode());
        assertTrue(result.reasons().stream().anyMatch(s -> s.contains("forte similarit")));
    }

    @Test
    void incompatibleRowsFallBackAndCanBeRefreshed() throws Exception {
        UUID profile = addSkill();
        UUID job = create("Version", skill);
        drain();
        for (String mutation : List.of("task_type='other'", "text_version='old'", "dimensions=12",
                "model='obsolete'", "content_hash=repeat('0',64)")) {
            jdbc.update("update opportunity_embeddings set " + mutation + " where opportunity_id=?", job);
            assertEquals(RecommendationMode.RULE_BASED, feed.getMatch(student, job).match().mode());
            assertEquals(UPDATED, refresh.refreshOpportunity(job));
            assertEquals(RecommendationMode.HYBRID, feed.getMatch(student, job).match().mode());
        }
        jdbc.update("update profile_embeddings set content_hash=repeat('0',64) where profile_id=?", profile);
        assertEquals(RecommendationMode.RULE_BASED, feed.getMatch(student, job).match().mode());
        profileVectors.deleteById(profile);
        assertEquals(RecommendationMode.RULE_BASED, feed.getMatch(student, job).match().mode());
    }

    @Test
    void similarCombinesJaccardAndCosineAndRejectsStaleOrMissingVectors() throws Exception {
        UUID source = create("Source", skill);
        UUID other = create("Angle", skill + ", extra");
        drain();
        tx.executeWithoutResult(status -> {
            status.setRollbackOnly();
            jdbc.update("update opportunities set closed_at=now() where id not in (?,?)", source, other);
            checkSimilar(source, other);
        });
    }

    private void checkSimilar(UUID source, UUID other) {
        var result = similar.getSimilar(student, source, 20);
        assertFalse(result.stream().anyMatch(i -> i.opportunity().id().equals(source)));
        var match = result.stream().filter(i -> i.opportunity().id().equals(other)).findFirst().orElseThrow();
        assertEquals(50d, match.skillScore());
        assertEquals(60d, match.semanticScore(), 1e-8);
        assertEquals(56d, match.similarityScore());
        jdbc.update("update opportunities set title='Edited' where id=?", other);
        entityManager.clear();
        var fallback = similar.getSimilar(student, source, 20).stream()
                .filter(i -> i.opportunity().id().equals(other)).findFirst().orElseThrow();
        assertEquals(RecommendationMode.RULE_BASED, fallback.mode());
        assertEquals(50d, fallback.similarityScore());
        jobVectors.deleteById(source);
        jobVectors.flush();
        entityManager.clear();
        assertEquals(List.of(fallback), similar.getSimilar(student, source, 1));
        assertEquals(2, provider.requests.size());
    }

    @Test
    void rolledBackEventsAreIgnoredAndOldSnapshotsCannotOverwriteNewerData() throws Exception {
        tx.executeWithoutResult(status -> {
            create("Rollback", skill);
            addSkill();
            status.setRollbackOnly();
        });
        drain();
        assertTrue(provider.requests.isEmpty());
        assertTrue(profileRepo.findByUserEmail(student.getEmail()).isEmpty());
        UUID id = create("Before", skill);
        drain();
        var old = persistence.prepare(OPPORTUNITY, id).orElseThrow();
        tx.executeWithoutResult(status -> {
            jdbc.update("update opportunities set title='After' where id=?", id);
            publisher.publishEvent(new EmbeddingRefreshEvent(OPPORTUNITY, id));
        });
        drain();
        assertEquals(STALE, persistence.persistIfCurrent(old, vector(0,1)));
        assertArrayEquals(vector(1,0), jobVectors.findById(id).orElseThrow().getEmbedding());
        assertEquals(UNCHANGED, refresh.refreshOpportunity(id));
        assertEquals(NOT_FOUND, refresh.refreshOpportunity(UUID.randomUUID()));
        assertEquals(2, provider.requests.size());
    }

    @Test
    void concurrentFirstWritesConvergeOnOneRow() throws Exception {
        UUID id = create("Concurrent", skill);
        drain();
        jobVectors.deleteById(id);
        var snapshot = persistence.prepare(OPPORTUNITY, id).orElseThrow();
        var barrier = new CyclicBarrier(4);
        try (var pool = Executors.newFixedThreadPool(4)) {
            var writes = java.util.stream.IntStream.range(0,4).mapToObj(i -> pool.submit(() -> {
                barrier.await(5, TimeUnit.SECONDS);
                return persistence.persistIfCurrent(snapshot, vector(1,0));
            })).toList();
            int updated = 0;
            for (var write : writes) {
                var result = write.get(10, TimeUnit.SECONDS);
                if (result == UPDATED) updated++;
                else assertEquals(UNCHANGED, result);
            }
            assertEquals(1, updated);
        }
    }

    @Test
    void devBackfillTargetsDemoRowsOnlyAndIsIdempotent() throws Exception {
        UUID id = create("Private", skill);
        drain();
        jobVectors.deleteById(id);
        UUID demo = jdbc.queryForObject("select id from opportunities where title='Java Backend Internship'", UUID.class);
        jobVectors.deleteById(demo);
        provider.requests.clear();
        backfill.backfill();
        drain();
        assertTrue(jobVectors.existsById(demo));
        assertFalse(jobVectors.existsById(id));
        backfill.backfill();
        drain();
        assertEquals(1, provider.requests.size());
    }

    @Test
    void blankProfileRemovesStoredVectorAndRepeatedEventsSkipGeneration() throws Exception {
        UUID profile = addSkill();
        drain();
        assertTrue(profileVectors.existsById(profile));
        tx.executeWithoutResult(status -> {
            for (int i=0; i<5; i++) publisher.publishEvent(new EmbeddingRefreshEvent(PROFILE, profile));
        });
        drain();
        assertEquals(1, provider.requests.size());
        tx.executeWithoutResult(status -> {
            jdbc.update("update profiles set skills='[]'::jsonb where id=?", profile);
            publisher.publishEvent(new EmbeddingRefreshEvent(PROFILE, profile));
        });
        drain();
        assertFalse(profileVectors.existsById(profile));
        assertEquals(1, provider.requests.size());
    }

    @Test
    void initialProfileCanUsePreferencesSavedBeforeProfileCreation() throws Exception {
        preferences.updatePreferences(student, new CareerPreferenceRequest(List.of(), List.of(), List.of(),
                List.of("Cloud Architect"), List.of()));
        drain();
        assertTrue(provider.requests.isEmpty());
        UUID profile = UUID.fromString(profiles.getProfileByEmail(student.getEmail()).id());
        drain();
        assertTrue(profileVectors.existsById(profile));
        assertEquals(1, provider.requests.size());
        assertTrue(provider.requests.getFirst().contains("cloud architect"));
    }

    @Test
    void editingAnOfferReplacesItsVectorAndDeletingItRemovesIt() throws Exception {
        UUID job = create("Before", skill);
        drain();
        String initial = jobVectors.findById(job).orElseThrow().getContentHash();
        jobs.update(job, new CreateOpportunityRequest("Angle", "Hybrid QA", "Test", "Casa", "CDI", skill),
                recruiter.getEmail());
        drain();
        var edited = jobVectors.findById(job).orElseThrow();
        assertNotEquals(initial, edited.getContentHash());
        assertArrayEquals(vector(3,4), edited.getEmbedding());
        jobs.delete(job, recruiter.getEmail());
        drain();
        assertFalse(jobVectors.existsById(job));
    }

    @Test
    void removingTheOnlySkillRemovesTheProfileVector() throws Exception {
        UUID profile = addSkill();
        drain();
        assertTrue(profileVectors.existsById(profile));
        String skillId = profiles.getProfileByEmail(student.getEmail()).skills().getFirst().id();
        profiles.removeSkill(student.getEmail(), skillId);
        drain();
        assertFalse(profileVectors.existsById(profile));
    }
}
