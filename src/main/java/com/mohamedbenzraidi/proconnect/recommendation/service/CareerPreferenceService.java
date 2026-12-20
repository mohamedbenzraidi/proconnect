package com.mohamedbenzraidi.proconnect.recommendation.service;

import com.mohamedbenzraidi.proconnect.profile.ProfileRepository;
import com.mohamedbenzraidi.proconnect.recommendation.dto.CareerPreferenceDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.CareerPreferenceRequest;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingTarget;
import com.mohamedbenzraidi.proconnect.recommendation.entity.CareerPreference;
import com.mohamedbenzraidi.proconnect.recommendation.event.EmbeddingRefreshEvent;
import com.mohamedbenzraidi.proconnect.recommendation.repository.CareerPreferenceRepository;
import com.mohamedbenzraidi.proconnect.user.User;
import com.mohamedbenzraidi.proconnect.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;

@Service
@RequiredArgsConstructor
public class CareerPreferenceService {
    private final CareerPreferenceRepository careerPreferenceRepository;
    private final UserRepository userRepository;
    private final ProfileRepository profileRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Transactional(readOnly = true)
    public CareerPreferenceDto getPreferences(User user){
        return careerPreferenceRepository.findByUserId(user.getId())
                .map(CareerPreferenceDto::fromEntity)
                .orElseGet(CareerPreferenceDto::empty);
    }

    @Transactional
    public CareerPreferenceDto updatePreferences(User user, CareerPreferenceRequest request) {
        // The preference row may not exist yet. Serialize replacements on its stable owner.
        User owner = userRepository.findByIdForUpdate(user.getId()).orElseThrow();
        CareerPreference preference = careerPreferenceRepository.findByUserId(user.getId())
                .orElseGet(() -> CareerPreference.builder().user(owner).build());

        preference.setPreferredLocations(cleanList(request.preferredLocations()));
        preference.setPreferredEmploymentTypes(cleanList(request.preferredEmploymentTypes()));

        preference.setPreferredWorkArrangements(
                new ArrayList<>(
                        request.preferredWorkArrangements()
                                .stream()
                                .distinct()
                                .toList()
                )
        );

        preference.setTargetRoles(
                cleanList(request.targetRoles())
        );

        preference.setAreasOfInterest(
                cleanList(request.areasOfInterest())
        );

        CareerPreference saved = careerPreferenceRepository.save(preference);

        profileRepository.findByUserEmail(user.getEmail())
                .ifPresent(profile ->

                        eventPublisher.publishEvent(
                                new EmbeddingRefreshEvent(
                                        EmbeddingTarget.PROFILE,
                                        profile.getId()
                                )
                        )
                );

        return CareerPreferenceDto.fromEntity(saved);
    }

    private List<String> cleanList(List<String> values) {
        return new ArrayList<>(
                values.stream()
                        .map(String::trim)
                        .filter(value -> !value.isBlank())
                        .distinct()
                        .toList()
        );
    }


}
