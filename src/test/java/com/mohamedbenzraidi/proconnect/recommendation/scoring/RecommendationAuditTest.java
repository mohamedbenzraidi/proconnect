package com.mohamedbenzraidi.proconnect.recommendation.scoring;

import com.mohamedbenzraidi.proconnect.opportunity.*;
import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.profile.dto.*;
import com.mohamedbenzraidi.proconnect.recommendation.config.RecommendationProperties;
import com.mohamedbenzraidi.proconnect.recommendation.dto.*;
import com.mohamedbenzraidi.proconnect.recommendation.service.RecommendationExplanationService;
import com.mohamedbenzraidi.proconnect.recommendation.util.*;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.*;

import static org.junit.jupiter.api.Assertions.*;

class RecommendationAuditTest {
    @Test
    void perfectPreferencesRemainWithinStrictBounds() {
        var job = new OpportunityDto(null,"Java","Org","Java","Casa","CDI",
                null,null,null,null,null,WorkArrangement.HYBRID,null,null,null,null, null);
        var prefs = new CareerPreferenceDto(List.of("Casa"),List.of("CDI"),
                List.of(WorkArrangement.HYBRID),List.of("Java"),List.of("Java"));
        var result = engine.score(null,prefs,job);
        assertAll(
                () -> assertEquals(100d, result.preferences().score()),
                () -> assertEquals(100d, result.score()));
    }

    @Test
    void invalidConfigurationsAreRejectedByValidation() {
        try (var factory = jakarta.validation.Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            var properties = new RecommendationProperties();
            assertTrue(validator.validate(properties).isEmpty());
            properties.setSkills(-1);
            assertFalse(validator.validate(properties).isEmpty());
            properties.setSkills(101);
            assertFalse(validator.validate(properties).isEmpty());
            properties.setSkills(0);
            properties.setExperience(0);
            properties.setEducation(0);
            properties.setPreferences(0);
            assertFalse(validator.validate(properties).isEmpty());
        }
    }

    private final SkillMatchingScorer skills = new SkillMatchingScorer(new SkillNormalizer());
    private final ExperienceScorer experience = new ExperienceScorer();
    private final EducationScorer education = new EducationScorer(new EducationNormalizer());
    private final PreferenceScorer preferences = new PreferenceScorer(new PreferenceNormalizer());
    private final WeightedRecommendationScorer engine = new WeightedRecommendationScorer(
            skills, experience, education, preferences, new RecommendationProperties());
    private final RecommendationExplanationService explanations = new RecommendationExplanationService();

    @Test
    void canonicalSetsAndFractionalBonus() {
        var result = skills.score(Arrays.asList(null, "ＪＳ", " javascript ", "k8s"),
                "js;JS\nJava", "Java,Kubernetes,Go");
        assertEquals(List.of("javascript"), result.matchingSkills());
        assertEquals(List.of("go"), result.missingPreferredSkills());
        assertEquals(52.5, result.score());
        assertNull(skills.score(null, ";, ", null).score());
        assertEquals(0, skills.score(null, null, "Go").score());
    }

    @Test
    void durationAgreesWithExplicitCalendarIncludingLeapDay() {
        var end = LocalDate.of(2024, 3, 5);
        var dates = new HashSet<LocalDate>();
        var periods = new ArrayList<ExperienceDto>();
        Random random = new Random(42);
        for (int i = 0; i < 50; i++) {
            var start = end.minusDays(random.nextInt(180));
            var finish = start.plusDays(random.nextInt(9));
            boolean ongoing = i == 0;
            for (var d = start; !d.isAfter(end) && (ongoing || !d.isAfter(finish)); d = d.plusDays(1))
                dates.add(d);
            periods.add(new ExperienceDto(null, "Lab", "Dev", start.toString(),
                    ongoing ? null : finish.toString(), ongoing, null));
        }
        periods.add(periods.getFirst());
        periods.add(new ExperienceDto(null,"Lab","Dev","2024-03-04","2024-02-29",false,null));
        var result = experience.score(periods, 12, end);
        assertEquals(1, result.ignoredExperiences());
        assertEquals(dates.size(), result.totalExperienceDays());
        assertEquals(dates.size() * 100.0 / 360, result.score(), 1e-9);
        assertThrows(IllegalArgumentException.class, () -> experience.score(periods, -1));
    }

    @Test
    void ongoingRelatedDegree() {
        var studies = List.of(new EducationDto(null,"School","Licence","Informatique","2022-01-01",null));
        var date = LocalDate.of(2024,1,1);
        for (String type : List.of("STAGE","CDI")) {
            var result = education.score(studies, EducationLevel.MASTER, "Génie logiciel", type, date);
            assertEquals(type.equals("STAGE") ? 73 : 61.75, result.score(), 1e-9);
        }
    }

    @Test
    void genericRoleAndInterestTokens() {
        var job = new OpportunityDto(null,"Android Developer","Org","Cloud systems","Fès","CDI",
                null,null,null,null,null,WorkArrangement.HYBRID,null,null,null,null, null);
        var prefs = new CareerPreferenceDto(List.of("Fez"), List.of("STAGE"), List.of(WorkArrangement.HYBRID),
                List.of("Backend Developer"), List.of("Cloud and Security"));
        var result = preferences.score(prefs, job);
        assertEquals(50, result.targetRoleScore());
        assertEquals(50, result.interestScore());
        assertEquals(60, result.score(), 1e-9);
    }

    @Test
    void allCombinationsOfAbsentZeroAndFullCriteria() {
        Double[] values = {null, 0d, 100d};
        for (Double s : values) for (Double x : values) for (Double e : values) for (Double p : values) {
            var result = engine.combine(new SkillMatchResult(s,List.of(),List.of(),List.of(),List.of()),
                    new ExperienceMatchResult(x,0,null,0,0), new EducationMatchResult(e,null,null,null,null,null),
                    new PreferenceMatchResult(p,null,null,null,null,null));
            int available = 75 - (s == null ? 40 : 0) - (x == null ? 15 : 0)
                    - (e == null ? 10 : 0) - (p == null ? 10 : 0);
            int earned = (Objects.equals(s,100d) ? 40 : 0) + (Objects.equals(x,100d) ? 15 : 0)
                    + (Objects.equals(e,100d) ? 10 : 0) + (Objects.equals(p,100d) ? 10 : 0);
            assertEquals(available * 100d / 75, result.coveragePercentage(), 1e-9);
            if (available == 0) assertNull(result.score());
            else {
                assertTrue(result.score() >= 0 && result.score() <= 100);
                assertEquals(earned * 100d / available, result.score(), 1e-9);
            }
        }
    }

    private List<String> reasons(Integer required) {
        var period = new ExperienceDto(null,"Lab","Dev","2020-01-01","2020-01-31",false,null);
        return explanations.generateReasons(engine.combine(skills.score(null,null,null),
                experience.score(List.of(period), required), education.score(null,null,null,null),
                new PreferenceMatchResult(null,null,null,null,null,null)));
    }

    @Test
    void everyPreferenceSubsetRedistributesWithoutOvershoot() {
        var job = new OpportunityDto(null, "Java", "Org", "Cloud", "Casa", "CDI",
                null, null, null, null, null, WorkArrangement.HYBRID, null, null, null, null, null);
        for (int mask = 0; mask < 32; mask++) {
            var prefs = new CareerPreferenceDto(
                    (mask & 1) == 0 ? List.of() : List.of("Casa"),
                    (mask & 2) == 0 ? List.of() : List.of("CDI"),
                    (mask & 4) == 0 ? List.of() : List.of(WorkArrangement.HYBRID),
                    (mask & 8) == 0 ? List.of() : List.of("Java"),
                    (mask & 16) == 0 ? List.of() : List.of("Cloud"));
            var result = engine.score(null, prefs, job);
            if (mask == 0) {
                assertNull(result.preferences().score());
                assertNull(result.score());
            } else {
                assertEquals(100d, result.preferences().score(), "mask " + mask);
                assertEquals(100d, result.score(), "mask " + mask);
            }
        }
    }

    @Test
    void textWithoutUsableTokensIsUnavailableWhileUnmatchedTextScoresZero() {
        var prefs = new CareerPreferenceDto(List.of(), List.of(), List.of(), List.of("Java"), List.of("AI"));
        for (String title : Arrays.asList(null, "", "   ", "the and", "...")) {
            var job = new OpportunityDto(null, title, "Org", null, null, null, null, null);
            var result = preferences.score(prefs, job);
            assertNull(result.targetRoleScore());
            assertNull(result.interestScore());
            assertNull(result.score());
        }
        var job = new OpportunityDto(null, "React", "Org", null, null, null, null, null);
        assertEquals(0d, preferences.score(prefs, job).score());
    }

    @Test
    void explanationDistinguishesPartialFromNoExperience() {
        assertTrue(reasons(2).getFirst().contains("partiellement"));
        var result = engine.combine(skills.score(null,null,null), experience.score(List.of(), 1),
                education.score(null,null,null,null), new PreferenceMatchResult(null,null,null,null,null,null));
        assertEquals(0d, result.score());
        assertTrue(explanations.generateReasons(result).getFirst().contains("pas d'expérience"));
    }

    @Test
    void missingEvidenceHasExplanation() {
        assertTrue(reasons(null).getFirst().contains("insuffisantes"));
    }

    @Test
    void fulfilledExperienceHasExplanation() {
        assertTrue(reasons(1).getFirst().contains("répondez"));
    }

    @Test
    void zeroRequirementIsExplicit() {
        assertTrue(reasons(0).getFirst().contains("Aucune"));
    }
}
