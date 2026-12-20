package com.mohamedbenzraidi.proconnect.recommendation.embedding;

import com.mohamedbenzraidi.proconnect.profile.Profile;
import com.mohamedbenzraidi.proconnect.profile.dto.SkillDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.CareerPreferenceDto;
import com.mohamedbenzraidi.proconnect.recommendation.util.SkillNormalizer;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class EmbeddingTextBuilderTest {

    private final EmbeddingTextBuilder builder =
            new EmbeddingTextBuilder(new SkillNormalizer());

    private final EmbeddingFingerprint fingerprint =
            new EmbeddingFingerprint();

    private SkillDto skill(String name) {

        return new SkillDto(
                UUID.randomUUID().toString(),
                name
        );
    }

    @Test
    void shouldGenerateDeterministicText() {

        Profile first = Profile.builder()
                .skills(List.of(
                        skill("Java"),
                        skill("SpringBoot"),
                        skill("Docker")
                ))
                .build();

        Profile second = Profile.builder()
                .skills(List.of(
                        skill("docker"),
                        skill("JAVA"),
                        skill("Spring Boot")
                ))
                .build();

        String firstText = builder.buildProfileText(
                first,
                CareerPreferenceDto.empty()
        );

        String secondText = builder.buildProfileText(
                second,
                CareerPreferenceDto.empty()
        );

        assertEquals(firstText, secondText);
    }

    @Test
    void shouldReturnEmptyTextWithoutProfileInformation() {

        String text = builder.buildProfileText(
                Profile.builder().build(),
                CareerPreferenceDto.empty()
        );

        assertTrue(text.isBlank());
    }

    @Test
    void shouldGenerateSameFingerprintForSameContent() {

        String first = fingerprint.generate(
                "Skills: java, docker",
                "gemini-embedding-001",
                768
        );

        String second = fingerprint.generate(
                "Skills: java, docker",
                "gemini-embedding-001",
                768
        );

        assertEquals(first, second);
        assertEquals(64, first.length());
    }

    @Test
    void shouldChangeFingerprintWhenContentChanges() {

        String first = fingerprint.generate(
                "Skills: java",
                "gemini-embedding-001",
                768
        );

        String second = fingerprint.generate(
                "Skills: java, docker",
                "gemini-embedding-001",
                768
        );

        assertNotEquals(first, second);
    }

    @Test
    void shouldChangeFingerprintWhenModelChanges() {

        String first = fingerprint.generate(
                "Skills: java",
                "gemini-embedding-001",
                768
        );

        String second = fingerprint.generate(
                "Skills: java",
                "another-model",
                768
        );

        assertNotEquals(first, second);
    }

    @Test
    void shouldChangeFingerprintWhenDimensionsChange() {

        String first = fingerprint.generate(
                "Skills: java",
                "gemini-embedding-001",
                768
        );

        String second = fingerprint.generate(
                "Skills: java",
                "gemini-embedding-001",
                1536
        );

        assertNotEquals(first, second);
    }
}