package com.mohamedbenzraidi.proconnect.opportunity;

import com.mohamedbenzraidi.proconnect.user.User;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Repository
public interface OpportunityRepository extends JpaRepository<Opportunity, UUID> {
    List<Opportunity> findAllByOrderByCreatedAtDesc();
    List<Opportunity> findByRecruiterOrderByCreatedAtDesc(User recruiter);

    @Query("""
        SELECT o FROM Opportunity o WHERE o.closedAt IS NULL
            AND (o.expiresAt IS NULL OR o.expiresAt > :now)
            AND o.recruiter.id <> :userId
            AND NOT EXISTS (
                SELECT a.id FROM Application a WHERE a.opportunity.id = o.id
                    AND a.applicant.id  = :userId
                )
    """)
    List<Opportunity> findEligibleOpportunities(
            @Param("userId") UUID userId,
            @Param("now")Instant now
    );

    @Query("""
    SELECT o.id
    FROM Opportunity o
    WHERE o.recruiter.email LIKE '%@proconnect.example'
    ORDER BY o.id
    """)
    List<UUID> findDemoOpportunityIds(Pageable pageable);



}
