package com.mohamedbenzraidi.proconnect.recommendation.service;

import com.mohamedbenzraidi.proconnect.profile.Profile;
import com.mohamedbenzraidi.proconnect.profile.ProfileRepository;
import com.mohamedbenzraidi.proconnect.recommendation.dto.ConnectionRecommendationDto;
import com.mohamedbenzraidi.proconnect.recommendation.util.SimilarityUtils;
import com.mohamedbenzraidi.proconnect.recommendation.util.SkillNormalizer;
import com.mohamedbenzraidi.proconnect.user.Role;
import com.mohamedbenzraidi.proconnect.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class ConnectionRecommendationService {

    private final ProfileRepository profileRepository;
    private final SkillNormalizer skillNormalizer;


    public List<ConnectionRecommendationDto> getRecommendations(User user, int limit){
        limit = Math.max(1, Math.min(limit, 20));

        Profile source = profileRepository
                .findByUserEmail(user.getEmail())
                .orElse(null);
        if (source == null) return List.of();
        Set<String> sourceSkills = getSkills(source);

        return profileRepository
                .findConnectionCandidates(user.getId(), Role.ADMIN)
                .stream()
                .map(candidate -> score(source, sourceSkills, candidate))
                .filter(Objects::nonNull)
                .sorted(Comparator
                        .comparingDouble(
                                ConnectionRecommendationDto::score
                        )
                        .reversed()
                        .thenComparing(ConnectionRecommendationDto::userId))
                .limit(limit)
                .toList();
    }


    private ConnectionRecommendationDto score(Profile source, Set<String> sourceSkills, Profile candidate){
        Set<String> candidateSkills = getSkills(candidate);

        Set<String> sharedSkills = new TreeSet<>(sourceSkills);
        sharedSkills.retainAll(candidateSkills);

        Double skillScore = SimilarityUtils.jaccard(sourceSkills, candidateSkills);

        Double locationScore = scoreLocation(source.getLocation(), candidate.getLocation());

        Double finalScore = SimilarityUtils.weighted(
                skillScore, 0.80,
                locationScore, 0.20
        );

        if(finalScore == null || finalScore <= 0){
            return null;
        }

        List<String> reasons = new ArrayList<>();

        if(!sharedSkills.isEmpty()){
            reasons.add(
                    "Shared professional skills: "
                            + String.join(", ", sharedSkills)
            );
        }

        if(Double.valueOf(100.0).equals(locationScore)){
            reasons.add("Located in the same area");
        }

        User candidateUser = candidate.getUser();

        return new ConnectionRecommendationDto(
                candidateUser.getId(),
                candidateUser.getFirstName(),
                candidateUser.getLastName(),
                candidate.getHeadline(),
                candidate.getAvatarUrl(),
                candidate.getLocation(),
                SimilarityUtils.round(finalScore),
                List.copyOf(sharedSkills),
                List.copyOf(reasons)

        );

    }

    private Set<String> getSkills(Profile profile){
        if(profile.getSkills() == null){
            return Set.of();
        }

        List<String> names = profile.getSkills()
                .stream()
                .filter(Objects::nonNull)
                .map(skill -> skill.name())
                .filter(Objects::nonNull)
                .toList();

        return skillNormalizer.normalizeAll(names);
    }

    private Double scoreLocation(String first, String second) {
        if(first == null || second == null || first.isBlank() || second.isBlank()){
            return null;
        }

        return first.trim().equalsIgnoreCase(second.trim())
                ? 100.0
                : 0.0;
    }

}
