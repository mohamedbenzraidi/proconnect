package com.mohamedbenzraidi.proconnect.profile;

import com.mohamedbenzraidi.proconnect.common.cache.CacheNames;
import com.mohamedbenzraidi.proconnect.common.exception.ApiException;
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
import org.springframework.http.HttpStatus;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;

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
    @Transactional // pas readOnly : crée le profil au premier accès
    public ProfileDto getProfileByEmail(String email) {
        Profile profile = profileRepository.findByUserEmail(email)
                .orElseGet(() -> createInitialProfile(email));
        return mapToDto(profile);
    }


    /** Profil d'un autre membre, en lecture. */
    @Transactional // pas readOnly : crée le profil au premier accès
    public ProfileDto getProfileByUserId(UUID userId) {
        String email = userRepository.findById(userId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Utilisateur introuvable"))
                .getEmail();
        return profileRepository.findByUserEmail(email)
                .map(this::mapToDto)
                .orElseGet(() -> mapToDto(createInitialProfile(email)));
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


    @CacheEvict(cacheNames = CacheNames.PROFILES, key = "#p0")
    @Transactional
    public ProfileDto updateExperience(String email, String id, ExperienceDto expDto) {
        Profile profile = findProfile(email);
        ExperienceDto updated = new ExperienceDto(id, expDto.company(), expDto.position(),
                expDto.startDate(), expDto.endDate(), expDto.isCurrent(), expDto.description());
        profile.setExperiences(replaceById(profile.getExperiences(), ExperienceDto::id, id, updated, "Expérience introuvable"));
        return saveAndRefresh(profile);
    }

    @CacheEvict(cacheNames = CacheNames.PROFILES, key = "#p0")
    @Transactional
    public ProfileDto updateEducation(String email, String id, EducationDto eduDto) {
        Profile profile = findProfile(email);
        EducationDto updated = new EducationDto(id, eduDto.institution(), eduDto.degree(),
                eduDto.fieldOfStudy(), eduDto.startDate(), eduDto.endDate());
        profile.setEducation(replaceById(profile.getEducation(), EducationDto::id, id, updated, "Formation introuvable"));
        return saveAndRefresh(profile);
    }

    @CacheEvict(cacheNames = CacheNames.PROFILES, key = "#p0")
    @Transactional
    public ProfileDto removeSkill(String email, String id) {
        Profile profile = findProfile(email);
        profile.setSkills(removeById(profile.getSkills(), SkillDto::id, id, "Compétence introuvable"));
        return saveAndRefresh(profile);
    }

    @CacheEvict(cacheNames = CacheNames.PROFILES, key = "#p0")
    @Transactional
    public ProfileDto removeExperience(String email, String id) {
        Profile profile = findProfile(email);
        profile.setExperiences(removeById(profile.getExperiences(), ExperienceDto::id, id, "Expérience introuvable"));
        return saveAndRefresh(profile);
    }

    @CacheEvict(cacheNames = CacheNames.PROFILES, key = "#p0")
    @Transactional
    public ProfileDto removeEducation(String email, String id) {
        Profile profile = findProfile(email);
        profile.setEducation(removeById(profile.getEducation(), EducationDto::id, id, "Formation introuvable"));
        return saveAndRefresh(profile);
    }

    private ProfileDto saveAndRefresh(Profile profile) {
        Profile saved = profileRepository.save(profile);
        publishEmbeddingRefresh(saved);
        return mapToDto(saved);
    }

    /** Appelé après l'enregistrement ou le retrait d'une photo. */
    @CacheEvict(cacheNames = CacheNames.PROFILES, key = "#p0")
    @Transactional
    public ProfileDto updateAvatarUrl(String email, String avatarUrl) {
        Profile profile = profileRepository.findByUserEmail(email)
                .orElseGet(() -> createInitialProfile(email));
        profile.setAvatarUrl(avatarUrl);
        return mapToDto(profileRepository.save(profile));
    }

    private Profile findProfile(String email) {
        return profileRepository.findByUserEmail(email)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Profil introuvable"));
    }

    // Une nouvelle liste plutôt qu'une modification en place : Hibernate détecte ainsi le changement de la colonne jsonb.
    private static <T> List<T> removeById(List<T> items, Function<T, String> idOf, String id, String notFound) {
        List<T> result = new ArrayList<>(items);
        if (!result.removeIf(item -> id.equals(idOf.apply(item)))) {
            throw new ApiException(HttpStatus.NOT_FOUND, notFound);
        }
        return result;
    }

    private static <T> List<T> replaceById(List<T> items, Function<T, String> idOf, String id, T replacement, String notFound) {
        List<T> result = new ArrayList<>(items);
        for (int i = 0; i < result.size(); i++) {
            if (id.equals(idOf.apply(result.get(i)))) {
                result.set(i, replacement);
                return result;
            }
        }
        throw new ApiException(HttpStatus.NOT_FOUND, notFound);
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
