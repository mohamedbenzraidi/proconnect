package com.mohamedbenzraidi.proconnect.opportunity;

import com.mohamedbenzraidi.proconnect.opportunity.dto.ApplicationDTO;
import com.mohamedbenzraidi.proconnect.opportunity.dto.CreateOpportunityRequest;
import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;

import java.util.List;
import java.util.UUID;

public interface OpportunityService {
    List<OpportunityDto> findAll();
    OpportunityDto create(CreateOpportunityRequest request);
    ApplicationDTO apply(UUID opportunityId, String userEmail);
    List<ApplicationDTO> getMyApplications(String userEmail);
    List<ApplicationDTO> getApplicationsForOpportunity(UUID OpportunityId);
    ApplicationDTO updateApplicationStatus(UUID applicationId, ApplicationStatus status);
    OpportunityDto findById(UUID id);
}