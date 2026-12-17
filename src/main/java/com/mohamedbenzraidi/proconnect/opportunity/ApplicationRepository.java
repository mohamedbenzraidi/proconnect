package com.mohamedbenzraidi.proconnect.opportunity;

import com.mohamedbenzraidi.proconnect.user.User;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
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

    /** Nombre de candidatures par offre et par statut, pour les offres d'un recruteur. */
    @Query("select a.opportunity.id, a.status, count(a) from Application a "
            + "where a.opportunity.recruiter = :recruiter group by a.opportunity.id, a.status")
    List<Object[]> countByStatusForRecruiter(User recruiter);

    @Modifying
    @Query("delete from Application a where a.opportunity = :opportunity")
    void deleteByOpportunity(Opportunity opportunity);
}
