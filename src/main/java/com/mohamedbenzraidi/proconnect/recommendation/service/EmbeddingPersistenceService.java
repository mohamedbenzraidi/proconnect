package com.mohamedbenzraidi.proconnect.recommendation.service;

import com.mohamedbenzraidi.proconnect.opportunity.Opportunity;
import com.mohamedbenzraidi.proconnect.opportunity.OpportunityRepository;
import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.profile.Profile;
import com.mohamedbenzraidi.proconnect.profile.ProfileRepository;
import com.mohamedbenzraidi.proconnect.recommendation.dto.CareerPreferenceDto;
import com.mohamedbenzraidi.proconnect.recommendation.embedding.*;
import com.mohamedbenzraidi.proconnect.recommendation.entity.BaseEmbedding;
import com.mohamedbenzraidi.proconnect.recommendation.entity.OpportunityEmbedding;
import com.mohamedbenzraidi.proconnect.recommendation.entity.ProfileEmbedding;
import com.mohamedbenzraidi.proconnect.recommendation.repository.CareerPreferenceRepository;
import com.mohamedbenzraidi.proconnect.recommendation.repository.OpportunityEmbeddingRepository;
import com.mohamedbenzraidi.proconnect.recommendation.repository.ProfileEmbeddingRepository;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import lombok.RequiredArgsConstructor;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;
import java.util.UUID;
import java.util.function.Supplier;

@Service
@RequiredArgsConstructor
public class EmbeddingPersistenceService {

    private final ProfileRepository profileRepository;
    private final OpportunityRepository opportunityRepository;
    private final CareerPreferenceRepository careerPreferenceRepository;
    private final ProfileEmbeddingRepository profileEmbeddingRepository;
    private final OpportunityEmbeddingRepository opportunityEmbeddingRepository;
    private final EmbeddingTextBuilder textBuilder;
    private final EmbeddingFingerprint fingerprint;
    private final EmbeddingClient embeddingClient;
    private final EntityManager entityManager;

    @Transactional(
            readOnly = true,
            propagation = Propagation.REQUIRES_NEW
    )
    public Optional<EmbeddingSnapshot> prepare(EmbeddingTarget target, UUID entityId){
        return switch (target){
            case PROFILE -> prepareProfile(entityId);
            case OPPORTUNITY -> prepareOpportunity(entityId);
        };
    }

    private Optional<EmbeddingSnapshot> prepareProfile(UUID profileId){
        return profileRepository.findById(profileId)
                .map(profile -> {
                    String text = buildProfileText(profile);

                    String storedHash = profileEmbeddingRepository
                            .findById(profileId)
                            .filter(this::compatible)
                            .map(BaseEmbedding::getContentHash)
                            .orElse(null);

                    return createSnapshot(
                            EmbeddingTarget.PROFILE,
                            profileId,
                            text,
                            storedHash
                    );
                });
    }

    private Optional<EmbeddingSnapshot> prepareOpportunity(UUID opportunityId){
        return opportunityRepository.findById(opportunityId)
                .map(opportunity  -> {
                    String text = textBuilder.buildOpportunityText(OpportunityDto.fromEntity(opportunity));

                    String storedHash = opportunityEmbeddingRepository
                            .findById(opportunityId)
                            .filter(this::compatible)
                            .map(BaseEmbedding::getContentHash)
                            .orElse(null);

                    return createSnapshot(
                            EmbeddingTarget.OPPORTUNITY,
                            opportunityId ,
                            text,
                            storedHash
                    );
                });
    }

    private String buildProfileText(Profile profile){
        CareerPreferenceDto preferences = careerPreferenceRepository
                .findByUserId(profile.getUser().getId())
                .map(CareerPreferenceDto::fromEntity)
                .orElseGet(CareerPreferenceDto::empty);

        return textBuilder.buildProfileText(profile, preferences);
    }

    private EmbeddingSnapshot createSnapshot(
            EmbeddingTarget target,
            UUID entityId,
            String text,
            String storedHash
    ){
        return new EmbeddingSnapshot(
                target,
                entityId,
                text,
                generateHash(text),
                storedHash
        );

    }

    private String generateHash(String text) {
        return fingerprint.generate(text, embeddingClient.getModel(), embeddingClient.getDimensions());
    }

    @Transactional(
            propagation = Propagation.REQUIRES_NEW
    )
    public EmbeddingRefreshResult persistIfCurrent(EmbeddingSnapshot snapshot, float[] vector){
        return switch (snapshot.target()){
            case PROFILE -> persistProfile(snapshot, vector);
            case OPPORTUNITY -> persistOpportunity(snapshot, vector);
        };
    }

    private EmbeddingRefreshResult persistProfile(EmbeddingSnapshot snapshot, float[] vector){
        // Lock the stable parent even when no embedding row exists yet.
        Profile profile = entityManager.find(Profile.class, snapshot.entityId(), LockModeType.PESSIMISTIC_WRITE);

        if(profile == null){
            return EmbeddingRefreshResult.NOT_FOUND;
        }

        // Preference replacements also serialize on this user.
        entityManager.lock(profile.getUser(), LockModeType.PESSIMISTIC_WRITE);
        String currentText = buildProfileText(profile);

        return persist(
                snapshot,
                currentText,
                vector,
                profileEmbeddingRepository,
                () -> new ProfileEmbedding(profile, vector, snapshot.contentHash(), embeddingClient.getModel())
        );
    }


    private EmbeddingRefreshResult persistOpportunity(
            EmbeddingSnapshot snapshot,
            float[] vector
    ) {

        Opportunity opportunity = entityManager.find(Opportunity.class, snapshot.entityId(),
                LockModeType.PESSIMISTIC_WRITE);

        if (opportunity == null) {

            return EmbeddingRefreshResult.NOT_FOUND;
        }

        String currentText =
                textBuilder.buildOpportunityText(
                        OpportunityDto.fromEntity(opportunity)
                );

        return persist(
                snapshot,
                currentText,
                vector,
                opportunityEmbeddingRepository,
                () -> new OpportunityEmbedding(
                        opportunity,
                        vector,
                        snapshot.contentHash(),
                        embeddingClient.getModel()
                )
        );
    }

    private boolean compatible(BaseEmbedding row) {
        return embeddingClient.getModel().equals(row.getModel())
                && embeddingClient.getDimensions() == row.getDimensions()
                && "SEMANTIC_SIMILARITY".equals(row.getTaskType())
                && EmbeddingTextBuilder.TEXT_VERSION.equals(row.getTextVersion());
    }

    private <T extends BaseEmbedding> EmbeddingRefreshResult persist(
            EmbeddingSnapshot snapshot,
            String currentText,
            float[] vector,
            JpaRepository<T, UUID> repository,
            Supplier<T> newEmbedding
    ){
        String currentHash = generateHash(currentText);

        if(!currentHash.equals(snapshot.contentHash())){
            return EmbeddingRefreshResult.STALE;
        }

        Optional<T> existing = repository.findById(snapshot.entityId());

        if(currentText.isBlank()){
            existing.ifPresent(repository::delete);
            return EmbeddingRefreshResult.NO_CONTENT;
        }

        if(existing.filter(this::compatible).isPresent() && currentHash.equals(existing.get().getContentHash())){
            return EmbeddingRefreshResult.UNCHANGED;
        }

        if(vector == null){
            throw new IllegalArgumentException(
                    "Embedding vector cannot be null"
            );
        }

        T entity;

        if(existing.isPresent()){
            entity = existing.get();
            entity.replace(
                    vector,
                    currentHash,
                    embeddingClient.getModel()
            );
        }else{
            entity = newEmbedding.get();
        }

        repository.save(entity);

        return EmbeddingRefreshResult.UPDATED;
    }
}
