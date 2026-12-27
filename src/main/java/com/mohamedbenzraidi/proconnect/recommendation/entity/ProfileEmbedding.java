package com.mohamedbenzraidi.proconnect.recommendation.entity;

import com.mohamedbenzraidi.proconnect.profile.Profile;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.Setter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.UUID;

@Entity
@Table(name = "profile_embeddings")
@Getter
public class ProfileEmbedding extends BaseEmbedding{

    @Id
    @Column(name = "profile_id")
    private UUID profileId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "profile_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Profile profile;

    public ProfileEmbedding(){}

    public ProfileEmbedding(Profile profile, float[] embedding, String contentHash, String model){
        this.profile = profile;
        replace(embedding, contentHash, model);
    }


}
