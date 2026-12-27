package com.mohamedbenzraidi.proconnect.recommendation.scoring;

import com.mohamedbenzraidi.proconnect.recommendation.util.ProfileDates;
import com.mohamedbenzraidi.proconnect.opportunity.EducationLevel;
import com.mohamedbenzraidi.proconnect.profile.dto.EducationDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.EducationMatchResult;
import com.mohamedbenzraidi.proconnect.recommendation.util.EducationNormalizer;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Set;

@Component
@RequiredArgsConstructor
public class EducationScorer {
    private static final double LEVEL_WEIGHT = 0.60;
    private static final double FIELD_WEIGHT = 0.40;

    private static final double RELATED_FIELD_SCORE = 70.0;

    private final EducationNormalizer normalizer;

    private static final List<Set<String>> RELATED_FIELDS =
            List.of(

                    Set.of(
                            "computer science",
                            "software engineering",
                            "computer engineering",
                            "information technology"
                    ),

                    Set.of(
                            "artificial intelligence",
                            "data science",
                            "machine learning",
                            "statistics"
                    ),

                    Set.of(
                            "cybersecurity",
                            "computer networking",
                            "information technology"
                    )
            );

    public EducationMatchResult score(
            List<EducationDto> educations,
            EducationLevel requiredLevel,
            String requiredField,
            String employmentType
    ){
        return score(
                educations,
                requiredLevel,
                requiredField,
                employmentType,
                LocalDate.now()
        );
    }

    public EducationMatchResult score(
            List<EducationDto> educations,
            EducationLevel requiredLevel,
            String requiredField,
            String employmentType,
            LocalDate asOf
    ){
        boolean hasLevelRequirement = requiredLevel != null;
        boolean hasFieldRequirement = requiredField != null && !requiredField.isBlank();

        if(!hasLevelRequirement && !hasFieldRequirement){
            return new EducationMatchResult(
                    null, null, null,
                    null, null, null
            );
        }

        EducationMatchResult bestResult = new EducationMatchResult(
                0.0,
                hasLevelRequirement ? 0.0 : null,
                hasFieldRequirement ? 0.0 : null,
                null,
                null,
                null
        );

        if(educations == null || educations.isEmpty()){
            return bestResult;
        }

        for(EducationDto education : educations){
            if(education == null){
                continue;
            }

            EducationStatus status = determineStatus(education, asOf);

            if(status == EducationStatus.NOT_STARTED){
                continue;
            }

            Double levelScore = hasLevelRequirement
                    ? calculateLevelScore(
                        education.degree(),
                        requiredLevel,
                        status,
                        employmentType
                    )
                    : null;

            Double fieldScore = hasFieldRequirement
                        ? calculateFieldScore(
                        education.fieldOfStudy(),
                        requiredField
                     )
                    : null;

            Double finalScore = combineScores(levelScore, fieldScore);

            if(finalScore > bestResult.score()){
                Boolean inProgress = switch (status) {
                    case IN_PROGRESS -> true;
                    case COMPLETED -> false;
                    default -> null;
                };

                bestResult = new EducationMatchResult(
                        finalScore,
                        levelScore,
                        fieldScore,
                        education.degree(),
                        education.fieldOfStudy(),
                        inProgress

                );
            }
        }

        return bestResult;
    }

    private double calculateLevelScore(
            String candidateDegree,
            EducationLevel requiredLevel,
            EducationStatus status,
            String employmentType
    ){
        EducationLevel candidateLevel = normalizer.normalizeDegree(candidateDegree);

        if(candidateLevel == null){
            return 0.0;
        }

        int candidateRank = getRank(candidateLevel);
        int requiredRank = getRank(requiredLevel);

        double score = Math.min(
                100.0,
                (candidateRank * 100.0) / requiredRank
        );

        if(status == EducationStatus.IN_PROGRESS && !"STAGE".equalsIgnoreCase(employmentType)){
            score *=0.75;
        }else if (status == EducationStatus.UNKNOWN){
            score *= 0.50;
        }

        return score;
    }

    private double calculateFieldScore(
            String candidateField,
            String requiredField
    ){
        String candidate = normalizer.normalizeField(candidateField);
        String required = normalizer.normalizeField(requiredField);


        if(candidate.isBlank()){
            return 0.0;
        }

        if(candidate.equals(required)){
            return 100.0;
        }

        boolean related = RELATED_FIELDS.stream()
                .anyMatch(group -> group.contains(candidate) && group.contains(required));

        return related ? RELATED_FIELD_SCORE : 0.0;
    }

    private double combineScores(Double levelScore, Double fieldScore){
        if(levelScore == null){
            return fieldScore;
        }

        if(fieldScore == null){
            return levelScore;
        }

        return (levelScore * LEVEL_WEIGHT) + (fieldScore * FIELD_WEIGHT);
    }

    private int getRank(EducationLevel level) {
        return switch (level){
            case HIGH_SCHOOL -> 1;
            case ASSOCIATE -> 2;
            case BACHELOR -> 3;
            case MASTER, ENGINEERING_DEGREE -> 4;
            case DOCTORATE -> 5;
        };
    }


    private EducationStatus determineStatus(EducationDto education, LocalDate asOf){
        try{
            if(education.startDate() == null || education.startDate().isBlank()){
                return EducationStatus.UNKNOWN;
            }

            LocalDate start = ProfileDates.parseStart(education.startDate());

            if(start.isAfter(asOf)){
                return EducationStatus.NOT_STARTED;
            }

            if(education.endDate() == null || education.endDate().isBlank()){
                return EducationStatus.IN_PROGRESS;
            }

            LocalDate end = ProfileDates.parseEnd(education.endDate());

            if(end.isBefore(start)){
                return EducationStatus.UNKNOWN;
            }

            return end.isAfter(asOf)
                    ? EducationStatus.IN_PROGRESS
                    : EducationStatus.COMPLETED;

        }catch (DateTimeParseException e){
            return EducationStatus.UNKNOWN;
        }
    }

    private enum EducationStatus{
        COMPLETED,
        IN_PROGRESS,
        NOT_STARTED,
        UNKNOWN
    }

}
