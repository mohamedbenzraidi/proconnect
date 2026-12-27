package com.mohamedbenzraidi.proconnect.recommendation.repository;

import com.mohamedbenzraidi.proconnect.recommendation.entity.ProfileEmbedding;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.UUID;

public interface ProfileEmbeddingRepository extends JpaRepository<ProfileEmbedding, UUID> {
}
