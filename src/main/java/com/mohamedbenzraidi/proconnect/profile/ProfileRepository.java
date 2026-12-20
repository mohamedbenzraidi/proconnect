package com.mohamedbenzraidi.proconnect.profile;

import com.mohamedbenzraidi.proconnect.user.Role;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ProfileRepository extends JpaRepository<Profile, UUID> {
    Optional<Profile> findByUserEmail(String email);

    @Query("""
    SELECT p.id
    FROM Profile p
    WHERE p.user.email LIKE '%@proconnect.example'
    ORDER BY p.id
    """)
    List<UUID> findDemoProfileIds(Pageable pageable);

    @Query("""
    SELECT p
    FROM Profile p
    JOIN FETCH p.user u
    WHERE u.id <> :userId
    AND u.role <> :excludedRole
    AND NOT EXISTS (
        SELECT c.id
        FROM Connection c
        WHERE
            (c.sender.id = :userId AND c.receiver.id = u.id)
            OR
            (c.receiver.id = :userId AND c.sender.id = u.id)
    )
    """)
    List<Profile> findConnectionCandidates(
            @Param("userId") UUID userId,
            @Param("excludedRole") Role excludedRole
    );
}