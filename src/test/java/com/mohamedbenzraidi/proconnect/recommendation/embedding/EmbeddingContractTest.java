package com.mohamedbenzraidi.proconnect.recommendation.embedding;

import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.recommendation.entity.ProfileEmbedding;
import com.mohamedbenzraidi.proconnect.recommendation.listener.EmbeddingRefreshListener;
import com.mohamedbenzraidi.proconnect.recommendation.service.EmbeddingPersistenceService;
import com.mohamedbenzraidi.proconnect.recommendation.service.EmbeddingService;
import com.mohamedbenzraidi.proconnect.recommendation.util.SimilarityUtils;
import com.mohamedbenzraidi.proconnect.recommendation.util.SkillNormalizer;
import org.junit.jupiter.api.Test;

import java.util.UUID;
import java.util.concurrent.Executor;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class EmbeddingContractTest {
    @Test
    void normalizedOpportunityTextAndFingerprintAreStable() {
        var job = new OpportunityDto(UUID.randomUUID(), "  Backend  Engineer ", "Org",
                "BUILD  APIs", "Casa", "CDI", "SpringBoot;JAVA, java", null);
        String text = new EmbeddingTextBuilder(new SkillNormalizer()).buildOpportunityText(job);
        assertEquals("Title: backend engineer\nRequired skills: java, spring boot\nDescription: build apis", text);
        String hash = new EmbeddingFingerprint().generate(text, "model", 768);
        assertTrue(hash.matches("[0-9a-f]{64}"));
        assertEquals("2a1168cd09ff18bbbc7c1cd22abb6d11c8ef7196ef3cf515937312e29c073216", hash);
    }

    @Test
    void entityRejectsMalformedVectorsAndClonesValidInput() {
        var row = new ProfileEmbedding();
        String hash = "a".repeat(64);
        for (var v : new float[][]{null, {}, {1}, new float[768], new float[769]}) {
            assertThrows(IllegalArgumentException.class, () -> row.replace(v, hash, "model"));
        }
        float[] v = new float[768];
        v[0] = 1;
        for (float invalid : new float[]{Float.NaN, Float.POSITIVE_INFINITY, Float.NEGATIVE_INFINITY}) {
            v[767] = invalid;
            assertThrows(IllegalArgumentException.class, () -> row.replace(v, hash, "model"));
        }
        v[767] = 0;
        assertThrows(IllegalArgumentException.class, () -> row.replace(v, "g".repeat(64), "model"));
        row.replace(v, hash, "model");
        v[0] = 0;
        assertEquals(1f, row.getEmbedding()[0]);
    }

    @Test
    void cosineClampsNegativeAndRejectsDegenerateVectors() {
        float[] axis = {1, 0};
        assertEquals(60, SimilarityUtils.cosine(axis, new float[]{3,4}), 1e-8);
        assertEquals(0, SimilarityUtils.cosine(axis, new float[]{-1,0}));
        assertEquals(0, SimilarityUtils.cosine(axis, new float[]{0,1}));
        for (float[] v : new float[][]{null, {}, {1}, {0,0}, {Float.NaN,1}}) {
            assertNull(SimilarityUtils.cosine(axis, v));
        }
    }

    @Test
    void disabledRefreshDoesNoWorkAndSchemaMismatchFailsFast() {
        var persistence = mock(EmbeddingPersistenceService.class);
        var provider = mock(EmbeddingClient.class);
        var executor = mock(Executor.class);
        when(provider.getDimensions()).thenReturn(768);
        var service = new EmbeddingService(persistence, provider, false);
        var listener = new EmbeddingRefreshListener(service, executor, false);
        UUID id = UUID.randomUUID();
        listener.submit(EmbeddingTarget.PROFILE, id);
        assertEquals(EmbeddingRefreshResult.DISABLED, service.refreshProfile(id));
        assertEquals(EmbeddingRefreshResult.DISABLED, service.refreshOpportunity(id));
        verifyNoInteractions(persistence, executor);
        verify(provider, never()).generateEmbedding(any());
        when(provider.getDimensions()).thenReturn(512);
        assertThrows(IllegalStateException.class, () -> new EmbeddingService(persistence, provider, true));
    }
}
