package com.mohamedbenzraidi.proconnect.opportunity;

import com.mohamedbenzraidi.proconnect.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Repository
public interface ApplicationRepository extends JpaRepository<Application, UUID> {
    boolean existsByOpportunityAndApplicant(Opportunity opportunity, User applicant);
    Optional<Application> findByOpportunityAndApplicant(Opportunity opportunity, User applicant);
    List<Application> findByApplicantOrderByAppliedAtDesc(User applicant);
    List<Application> findByOpportunityOrderByAppliedAtDesc(Opportunity opportunity);
}
