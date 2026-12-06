package com.mohamedbenzraidi.proconnect.notification;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface DeviceTokenRepository extends JpaRepository<DeviceToken, UUID> {
    Optional<DeviceToken> findByToken(String token);

    @Query("""
        SELECT d.token
        FROM DeviceToken d
        WHERE d.user.email = :email
    """)
    List<String> findTokensByUserEmail(@Param("email") String email);

    void deleteByTokenAndUser_Id(String token, UUID userId);

    void deleteByToken(String token);
}
