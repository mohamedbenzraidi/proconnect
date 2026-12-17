package com.mohamedbenzraidi.proconnect.opportunity;

import com.mohamedbenzraidi.proconnect.opportunity.dto.ApplicationDTO;
import com.mohamedbenzraidi.proconnect.opportunity.dto.CreateOpportunityRequest;
import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.opportunity.dto.RecruiterOpportunityDto;

import java.util.List;
import java.util.UUID;

public interface OpportunityService {
    List<OpportunityDto> findAll();
    OpportunityDto create(CreateOpportunityRequest request, String recruiterEmail);
    ApplicationDTO apply(UUID opportunityId, String userEmail);
    List<ApplicationDTO> getMyApplications(String userEmail);
    List<ApplicationDTO> getApplicationsForOpportunity(UUID OpportunityId, String recruiterEmail);
    ApplicationDTO updateApplicationStatus(UUID applicationId, ApplicationStatus status, String recruiterEmail);
    OpportunityDto findById(UUID id);
    List<RecruiterOpportunityDto> findMine(String recruiterEmail);
    OpportunityDto update(UUID id, CreateOpportunityRequest request, String recruiterEmail);
    void delete(UUID id, String recruiterEmail);
}