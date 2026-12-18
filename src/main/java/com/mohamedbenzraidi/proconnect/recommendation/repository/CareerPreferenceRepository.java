package com.mohamedbenzraidi.proconnect.recommendation.repository;

import com.mohamedbenzraidi.proconnect.recommendation.entity.CareerPreference;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;
import java.util.UUID;

@Repository
public interface CareerPreferenceRepository extends JpaRepository<CareerPreference, UUID> {
    Optional<CareerPreference> findByUserId(UUID userId);
}
