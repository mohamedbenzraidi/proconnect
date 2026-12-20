package com.mohamedbenzraidi.proconnect.recommendation.embedding;

import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.profile.Profile;
import com.mohamedbenzraidi.proconnect.profile.dto.ExperienceDto;
import com.mohamedbenzraidi.proconnect.profile.dto.SkillDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.CareerPreferenceDto;
import com.mohamedbenzraidi.proconnect.recommendation.util.SkillNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.*;

@Component
@RequiredArgsConstructor
public class EmbeddingTextBuilder {

    public static final String TEXT_VERSION = "v1";
    private static final int MAX_FIELD_LENGTH = 150;
    private static final int MAX_LIST_ITEMS = 20;
    private static final int MAX_TEXT_LENGTH = 3000;

    private final SkillNormalizer skillNormalizer;

    public String buildProfileText(Profile profile, CareerPreferenceDto preferences){
        StringBuilder text = new StringBuilder();

        if(profile != null){
            List<String> skills = safeList(profile.getSkills())
                    .stream()
                    .filter(Objects::nonNull)
                    .map(SkillDto::name)
                    .filter(Objects::nonNull)
                    .toList();

            appendCollection(
                    text,
                    "Skills",
                    skillNormalizer.normalizeAll(skills)
            );

            List<String> experienceRoles = safeList(profile.getExperiences())
                    .stream()
                    .filter(Objects::nonNull)
                    .map(ExperienceDto::position)
                    .filter(Objects::nonNull)
                    .toList();

            appendCollection(
                    text,
                    "Experience roles",
                    experienceRoles
            );

            List<String> education = safeList(profile.getEducation())
                    .stream()
                    .filter(Objects::nonNull)
                    .map(e -> formatEducation(e.degree(), e.fieldOfStudy()))
                    .toList();

            appendCollection(text, "Education", education);

        }

        if(preferences != null){
            appendCollection(text, "Target roles", preferences.targetRoles());
            appendCollection(text, "Professional intrests", preferences.areasOfInterest());
        }

        return truncate(text.toString().strip(), MAX_TEXT_LENGTH);
    }

    public String buildOpportunityText(OpportunityDto opportunity){
        Objects.requireNonNull(
                opportunity,
                "Opportunity cannot be null"
        );

        StringBuilder text = new StringBuilder();

        appendField(text, "Title", opportunity.title(), MAX_FIELD_LENGTH);

        appendCollection(
                text,
                "Required skills",
                skillNormalizer.parseSkills(opportunity.requiredSkills())
        );

        appendCollection(
                text,
                "Preferred skills",
                skillNormalizer.parseSkills(opportunity.preferredSkills())
        );

        appendField(
                text,
                "Description",
                opportunity.description(),
                1000
        );

        if(opportunity.requiredEducationLevel() != null){
            appendField(
                    text,
                    "Required education level",
                    opportunity.requiredEducationLevel()
                            .name()
                            .replace('_', ' '),
                    MAX_FIELD_LENGTH
            );
        }

        appendField(
                text,
                "Required field of study",
                opportunity.requiredFieldOfStudy(),
                MAX_FIELD_LENGTH
        );

        return truncate(text.toString().strip(), MAX_TEXT_LENGTH);
    }

    private String formatEducation(String degree, String field){
        String normalizedDegree = normalize(degree);
        String normalizedField = normalize(field);

        if(normalizedDegree.isBlank()){
            return normalizedField;
        }

        if (normalizedField.isBlank()){
            return normalizedDegree;
        }

        return normalizedDegree + " in " + normalizedField;
    }


    private void appendCollection(StringBuilder text, String label, Collection<String> values) {
        if (values == null || values.isEmpty()) {
            return;
        }

        List<String> normalized = values.stream()
                .filter(Objects::nonNull)
                .map(this::normalize)
                .filter(value -> !value.isBlank())
                .map(value -> truncate(value, MAX_FIELD_LENGTH))
                .distinct()
                .sorted()
                .limit(MAX_LIST_ITEMS)
                .toList();

        if(normalized.isEmpty()){
            return;
        }

        text.append(label)
                .append(": ")
                .append(String.join(", ", normalized))
                .append("\n");
    }

    private void appendField(StringBuilder text, String label, String value, int maxLength){
        String normalized = normalize(value);

        if(normalized.isBlank()){
            return;
        }

        text.append(label)
                .append(": ").
                append(truncate(normalized, maxLength))
                .append("\n");
    }

    private String normalize(String value){
        if(value == null || value.isBlank()){
            return "";
        }

        return Normalizer.normalize(value, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .strip()
                .replaceAll("(?U)\\s+", " ");
    }

    private String truncate(String value, int maxLength){
        int length = value.codePointCount(0, value.length());

        if(length <= maxLength){
            return value;
        }

        int endIndex = value.offsetByCodePoints(0, maxLength);

        return value.substring(0, endIndex);
    }

    private <T> List<T> safeList(List<T> values){
        return values == null ? List.of() : values;
    }


}
