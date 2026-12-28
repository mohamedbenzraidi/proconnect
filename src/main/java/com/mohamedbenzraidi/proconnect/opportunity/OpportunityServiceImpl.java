package com.mohamedbenzraidi.proconnect.opportunity;

import com.mohamedbenzraidi.proconnect.common.cache.CacheNames;
import com.mohamedbenzraidi.proconnect.common.exception.ApiException;
import com.mohamedbenzraidi.proconnect.opportunity.dto.ApplicationDTO;
import com.mohamedbenzraidi.proconnect.opportunity.dto.CreateOpportunityRequest;
import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.opportunity.dto.RecruiterOpportunityDto;
import com.mohamedbenzraidi.proconnect.opportunity.event.ApplicationStatusChangedEvent;
import com.mohamedbenzraidi.proconnect.opportunity.event.ApplicationSubmittedEvent;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.EmbeddingTarget;
import com.mohamedbenzraidi.proconnect.recommendation.event.EmbeddingRefreshEvent;
import com.mohamedbenzraidi.proconnect.user.Role;
import com.mohamedbenzraidi.proconnect.user.User;
import com.mohamedbenzraidi.proconnect.user.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.cache.annotation.Caching;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OpportunityServiceImpl implements OpportunityService {

    private final OpportunityRepository opportunityRepository;
    private final UserRepository userRepository;
    private final ApplicationRepository applicationRepository;
    private final ApplicationEventPublisher eventPublisher;



    @Override
    @Cacheable(
            cacheNames = CacheNames.OPPORTUNITIES,
            key = "'all'"
    )
    @Transactional(readOnly = true)
    public List<OpportunityDto> findAll() {
        return opportunityRepository.findAllByOrderByCreatedAtDesc()
                .stream()
                .map(OpportunityDto::fromEntity)
                .toList();
    }

    @Override
    @CacheEvict(
            cacheNames = CacheNames.OPPORTUNITIES,
            allEntries = true
    )
    @Transactional
    public OpportunityDto create(CreateOpportunityRequest request, String recruiterEmail) {

        User recruiter = userRepository.findByEmail(recruiterEmail)
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Recruteur introuvable"
                ));


        if (recruiter.getRole() != Role.RECRUITER) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Seuls les recruteurs peuvent publier une opportunité");
        }

        Opportunity opportunity = new Opportunity(
                request.title().trim(),
                request.organization().trim(),
                request.description().trim(),
                request.location().trim(),
                request.employmentType().trim(),
                request.requiredSkills() != null ? request.requiredSkills().trim() : null,
                recruiter
        );

        applyCriteria(opportunity, request);

        Opportunity saved = opportunityRepository.save(opportunity);

        eventPublisher.publishEvent(
                new EmbeddingRefreshEvent(
                        EmbeddingTarget.OPPORTUNITY,
                        saved.getId()
                )
        );

        return OpportunityDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public ApplicationDTO apply(UUID opportunityId, String userEmail) {
        Opportunity opportunity = opportunityRepository.findById(opportunityId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Opportunité introuvable"));

        if(!opportunity.isOpen()){
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Cette opportunité n'est plus disponible"
            );
        }

        User user = userRepository.findByEmailIgnoreCase(userEmail).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "Utilisateur Introuvable")
        );

        if(opportunity.getRecruiter().getId().equals(user.getId())){
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Vous ne pouvez pas postuler à votre propre opportunité"
            );
        }

        if(applicationRepository.existsByOpportunityAndApplicant(opportunity, user)){
            throw new ApiException(HttpStatus.CONFLICT, "Vous avez déjà postulé à cette opportunité");
        }


        Application application = new Application(opportunity, user);
        Application saved = applicationRepository.save(application);

        eventPublisher.publishEvent(
                new ApplicationSubmittedEvent(
                        opportunity.getRecruiter().getEmail(),
                        opportunity.getId(),
                        opportunity.getTitle(),
                        saved.getId()
                )
        );


        return ApplicationDTO.fromEntity(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationDTO> getMyApplications(String userEmail) {
        User user = userRepository.findByEmailIgnoreCase(userEmail).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "Utilisateur Introuvable")
        );


        return applicationRepository.findByApplicantOrderByAppliedAtDesc(user)
                .stream()
                .map(ApplicationDTO::fromEntity)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ApplicationDTO> getApplicationsForOpportunity(UUID opportunityId, String recruiterEmail) {

        Opportunity opportunity = opportunityRepository.findById(opportunityId).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "Opportunité Introuvable")
        );

        if(!opportunity.getRecruiter().getEmail().equalsIgnoreCase(recruiterEmail)){
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Vous ne pouvez pas consulter ces candidatures"
            );
        }

        return applicationRepository
                .findByOpportunityOrderByAppliedAtDesc(opportunity)
                .stream()
                .map(ApplicationDTO::fromEntity)
                .toList();
    }

    @Override
    @Transactional
    public ApplicationDTO updateApplicationStatus(UUID applicationId, ApplicationStatus status, String recruiterEmail) {
        if(status != ApplicationStatus.ACCEPTED && status != ApplicationStatus.REJECTED){
            throw new ApiException(HttpStatus.BAD_REQUEST, "Statut invalide. Utilisez ACCEPTED ou REJECTED.");
        }


        Application application = applicationRepository.findById(applicationId).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "Candidature introuvable")
        );

        Opportunity opportunity = application.getOpportunity();

        if (!opportunity.getRecruiter().getEmail().equalsIgnoreCase(recruiterEmail)) {
            throw new ApiException(
                    HttpStatus.FORBIDDEN,
                    "Vous ne pouvez pas modifier cette candidature"
            );
        }

        if(application.getStatus() == status){
            return ApplicationDTO.fromEntity(application);
        }

        if(application.getStatus() != ApplicationStatus.PENDING){
            throw new ApiException(
                    HttpStatus.CONFLICT,
                    "Cette candidature a déjà été traitée"
            );
        }

        application.setStatus(status);

        Application updated = applicationRepository.save(application);

        eventPublisher.publishEvent(
                new ApplicationStatusChangedEvent(
                        updated.getApplicant().getEmail(),
                        opportunity.getId(),
                        opportunity.getTitle(),
                        updated.getId(),
                        status == ApplicationStatus.ACCEPTED
                )
        );

        return ApplicationDTO.fromEntity(updated);
    }

    @Override
    @Cacheable(
            cacheNames = CacheNames.OPPORTUNITY_DETAILS,
            key = "#p0"
    )
    @Transactional(readOnly = true)
    public OpportunityDto findById(UUID id) {
        Opportunity opportunity = opportunityRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Opportunité introuvable"));

        return OpportunityDto.fromEntity(opportunity);
    }

    @Override
    @Transactional(readOnly = true)
    public List<RecruiterOpportunityDto> findMine(String recruiterEmail) {
        User recruiter = userRepository.findByEmailIgnoreCase(recruiterEmail).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "Utilisateur Introuvable")
        );

        Map<UUID, long[]> counts = new HashMap<>(); // [total, en attente]
        for (Object[] row : applicationRepository.countByStatusForRecruiter(recruiter)) {
            long[] c = counts.computeIfAbsent((UUID) row[0], k -> new long[2]);
            long n = (Long) row[2];
            c[0] += n;
            if (row[1] == ApplicationStatus.PENDING) c[1] += n;
        }

        return opportunityRepository.findByRecruiterOrderByCreatedAtDesc(recruiter)
                .stream()
                .map(o -> {
                    long[] c = counts.getOrDefault(o.getId(), new long[2]);
                    return RecruiterOpportunityDto.of(OpportunityDto.fromEntity(o), c[0], c[1]);
                })
                .toList();
    }

    @Override
    @Caching(evict = {
            @CacheEvict(cacheNames = CacheNames.OPPORTUNITIES, allEntries = true),
            @CacheEvict(cacheNames = CacheNames.OPPORTUNITY_DETAILS, key = "#p0")
    })
    @Transactional
    public OpportunityDto update(UUID id, CreateOpportunityRequest request, String recruiterEmail) {
        Opportunity opportunity = findOwned(id, recruiterEmail, "Vous ne pouvez pas modifier cette opportunité");

        opportunity.setTitle(request.title().trim());
        opportunity.setOrganization(request.organization().trim());
        opportunity.setDescription(request.description().trim());
        opportunity.setLocation(request.location().trim());
        opportunity.setEmploymentType(request.employmentType().trim());
        opportunity.setRequiredSkills(trimmed(request.requiredSkills()));
        applyCriteria(opportunity, request);

        eventPublisher.publishEvent(new EmbeddingRefreshEvent(EmbeddingTarget.OPPORTUNITY, opportunity.getId()));

        return OpportunityDto.fromEntity(opportunity);
    }

    /** Critères facultatifs utilisés par les recommandations. */
    private static void applyCriteria(Opportunity opportunity, CreateOpportunityRequest request) {
        opportunity.setMinExperienceMonths(request.minExperienceMonths());
        opportunity.setRequiredEducationLevel(request.requiredEducationLevel());
        opportunity.setRequiredFieldOfStudy(trimmed(request.requiredFieldOfStudy()));
        opportunity.setWorkArrangement(request.workArrangement());
        opportunity.setPreferredSkills(trimmed(request.preferredSkills()));
        opportunity.setExpiresAt(request.expiresAt());
    }

    private static String trimmed(String value) {
        return value != null ? value.trim() : null;
    }

    @Override
    @Caching(evict = {
            @CacheEvict(cacheNames = CacheNames.OPPORTUNITIES, allEntries = true),
            @CacheEvict(cacheNames = CacheNames.OPPORTUNITY_DETAILS, key = "#p0")
    })
    @Transactional
    public void delete(UUID id, String recruiterEmail) {
        Opportunity opportunity = findOwned(id, recruiterEmail, "Vous ne pouvez pas supprimer cette opportunité");
        applicationRepository.deleteByOpportunity(opportunity);
        opportunityRepository.delete(opportunity);
    }

    private Opportunity findOwned(UUID id, String recruiterEmail, String forbiddenMessage) {
        Opportunity opportunity = opportunityRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Opportunité introuvable"));
        if (!opportunity.getRecruiter().getEmail().equalsIgnoreCase(recruiterEmail)) {
            throw new ApiException(HttpStatus.FORBIDDEN, forbiddenMessage);
        }
        return opportunity;
    }
}
