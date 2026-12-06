package com.mohamedbenzraidi.proconnect.opportunity;

import com.mohamedbenzraidi.proconnect.common.cache.CacheNames;
import com.mohamedbenzraidi.proconnect.common.exception.ApiException;
import com.mohamedbenzraidi.proconnect.opportunity.dto.ApplicationDTO;
import com.mohamedbenzraidi.proconnect.opportunity.dto.CreateOpportunityRequest;
import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.user.User;
import com.mohamedbenzraidi.proconnect.user.UserRepository;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

@Service
public class OpportunityServiceImpl implements OpportunityService {

    private final OpportunityRepository opportunityRepository;
    private final UserRepository userRepository;
    private final ApplicationRepository applicationRepository;

    public OpportunityServiceImpl(OpportunityRepository opportunityRepository, UserRepository userRepository, ApplicationRepository applicationRepository) {
        this.opportunityRepository = opportunityRepository;
        this.userRepository = userRepository;
        this.applicationRepository = applicationRepository;
    }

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
    public OpportunityDto create(CreateOpportunityRequest request) {
        Opportunity opportunity = new Opportunity(
                request.title().trim(),
                request.organization().trim(),
                request.description().trim(),
                request.location().trim(),
                request.employmentType().trim(),
                request.requiredSkills() != null ? request.requiredSkills().trim() : null
        );

        Opportunity saved = opportunityRepository.save(opportunity);
        return OpportunityDto.fromEntity(saved);
    }

    @Override
    @Transactional
    public ApplicationDTO apply(UUID opportunityId, String userEmail) {
        Opportunity opportunity = opportunityRepository.findById(opportunityId)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Opportunité introuvable"));

        User user = userRepository.findByEmailIgnoreCase(userEmail).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "Utilisateur Introuvable")
        );

        if(applicationRepository.existsByOpportunityAndApplicant(opportunity, user)){
            throw new ApiException(HttpStatus.CONFLICT, "Vous avez déjà postulé à cette opportunité");
        }


        Application application = new Application(opportunity, user);
        Application saved = applicationRepository.save(application);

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
    public List<ApplicationDTO> getApplicationsForOpportunity(UUID opportunityId) {

        Opportunity opportunity = opportunityRepository.findById(opportunityId).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "Opportunité Introuvable")
        );


        return applicationRepository.findByOpportunityOrderByAppliedAtDesc(opportunity)
                .stream()
                .map(ApplicationDTO::fromEntity)
                .toList();
    }

    @Override
    public ApplicationDTO updateApplicationStatus(UUID applicationId, ApplicationStatus status) {
        if(status == null || status == ApplicationStatus.PENDING){
            throw new ApiException(HttpStatus.BAD_REQUEST, "Statut invalide. Utilisez ACCEPTED ou REJECTED.");
        }


        Application application = applicationRepository.findById(applicationId).orElseThrow(
                () -> new ApiException(HttpStatus.NOT_FOUND, "Candidature introuvable")
        );

        application.setStatus(status);

        Application updated = applicationRepository.save(application);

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
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Opportunity " + id.toString() + " not found"));

        return OpportunityDto.fromEntity(opportunity);
    }

    // TODO: ADD Update stuff with their appropriate cach handling
}