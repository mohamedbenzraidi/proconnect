package com.mohamedbenzraidi.proconnect.profile;

import com.mohamedbenzraidi.proconnect.common.cache.CacheNames;
import com.mohamedbenzraidi.proconnect.profile.dto.EducationDto;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingTarget;
import com.mohamedbenzraidi.proconnect.recommendation.event.EmbeddingRefreshEvent;
import com.mohamedbenzraidi.proconnect.user.User;
import com.mohamedbenzraidi.proconnect.profile.dto.ExperienceDto;
import com.mohamedbenzraidi.proconnect.profile.dto.ProfileDto;
import com.mohamedbenzraidi.proconnect.profile.dto.SkillDto;
import com.mohamedbenzraidi.proconnect.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ProfileService {

    private final ProfileRepository profileRepository;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Cacheable(
            cacheNames = CacheNames.PROFILES,
            key = "#p0"
    )
    @Transactional
    public ProfileDto getProfileByEmail(String email) {
        Profile profile = profileRepository.findByUserEmail(email)
                .orElseGet(() -> createInitialProfile(email));
        return mapToDto(profile);
    }


    @CacheEvict(
            cacheNames = CacheNames.PROFILES,
            key = "#p0"
    )
    @Transactional
    public ProfileDto updateProfile(String email, ProfileDto dto) {
        Profile profile = profileRepository.findByUserEmail(email)
                .orElseGet(() -> createInitialProfile(email));

        profile.setHeadline(dto.headline());
        profile.setBio(dto.bio());
        profile.setLocation(dto.location());
        profile.setAvatarUrl(dto.avatarUrl());

        Profile saved = profileRepository.save(profile);

        publishEmbeddingRefresh(saved);

        return mapToDto(saved);
    }


    @CacheEvict(
            cacheNames = CacheNames.PROFILES,
            key = "#p0"
    )
    @Transactional
    public ProfileDto addSkill(String email, SkillDto skillDto) {
        Profile profile = profileRepository.findByUserEmail(email)
                .orElseGet(() -> createInitialProfile(email));

        // Générer un ID unique si le client ne l'a pas fourni
        SkillDto newSkill = new SkillDto(
                skillDto.id() != null ? skillDto.id() : UUID.randomUUID().toString(),
                skillDto.name()
        );

        profile.getSkills().add(newSkill);

        Profile saved = profileRepository.save(profile);

        publishEmbeddingRefresh(saved);

        return mapToDto(saved);
    }


    @CacheEvict(
            cacheNames = CacheNames.PROFILES,
            key = "#p0"
    )
    @Transactional
    public ProfileDto addEducation(String email, EducationDto educationDto) {
        Profile profile = profileRepository.findByUserEmail(email)
                .orElseGet(() -> createInitialProfile(email));


        EducationDto newEducation = new EducationDto(
                educationDto.id() != null ? educationDto.id() : UUID.randomUUID().toString(),
                educationDto.institution(),
                educationDto.degree(),
                educationDto.fieldOfStudy(),
                educationDto.startDate(),
                educationDto.endDate()
        );

        profile.getEducation().add(newEducation);

        Profile saved = profileRepository.save(profile);

        publishEmbeddingRefresh(saved);

        return mapToDto(saved);
    }


    @CacheEvict(
            cacheNames = CacheNames.PROFILES,
            key = "#p0"
    )
    @Transactional
    public ProfileDto addExperience(String email, ExperienceDto expDto) {
        Profile profile = profileRepository.findByUserEmail(email)
                .orElseGet(() -> createInitialProfile(email));

        ExperienceDto newExp = new ExperienceDto(
                expDto.id() != null ? expDto.id() : UUID.randomUUID().toString(),
                expDto.company(),
                expDto.position(),
                expDto.startDate(),
                expDto.endDate(),
                expDto.isCurrent(),
                expDto.description()
        );

        profile.getExperiences().add(newExp);

        Profile saved = profileRepository.save(profile);

        publishEmbeddingRefresh(saved);

        return mapToDto(saved);
    }


    private Profile createInitialProfile(String email) {
        User user = userRepository.findByEmail(email)
                .orElseThrow(() -> new RuntimeException("Utilisateur non trouvé avec l'email: " + email));

        // Concurrent first requests must agree on the same profile id.
        userRepository.findByIdForUpdate(user.getId()).orElseThrow();
        var existing = profileRepository.findByUserEmail(email);
        if (existing.isPresent()) return existing.get();

        Profile newProfile = Profile.builder()
                .user(user)
                .build();

        Profile saved = profileRepository.save(newProfile);

        publishEmbeddingRefresh(saved);

        return saved;
    }


    private ProfileDto mapToDto(Profile profile) {
        User u = profile.getUser();
        return new ProfileDto(
                profile.getId().toString(),
                u.getId().toString(),
                u.getFirstName(),
                u.getLastName(),
                u.getEmail(),
                u.getRole(),
                profile.getHeadline(),
                profile.getBio(),
                profile.getLocation(),
                profile.getAvatarUrl(),
                profile.getSkills(),
                profile.getExperiences(),
                profile.getEducation()
        );
    }

    private void publishEmbeddingRefresh(Profile profile){
        eventPublisher.publishEvent(
                new EmbeddingRefreshEvent(EmbeddingTarget.PROFILE, profile.getId())
        );
    }
}
