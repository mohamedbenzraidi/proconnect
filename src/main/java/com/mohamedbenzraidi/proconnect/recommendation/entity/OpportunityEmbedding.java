package com.mohamedbenzraidi.proconnect.recommendation.entity;

import com.mohamedbenzraidi.proconnect.opportunity.Opportunity;
import jakarta.persistence.*;
import lombok.Getter;
import org.hibernate.annotations.OnDelete;
import org.hibernate.annotations.OnDeleteAction;

import java.util.UUID;

@Entity
@Table(name = "opportunity_embeddings")
@Getter
public class OpportunityEmbedding extends BaseEmbedding{

    @Id
    @Column(name = "opportunity_id")
    private UUID opportunityId;

    @MapsId
    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "opportunity_id", nullable = false)
    @OnDelete(action = OnDeleteAction.CASCADE)
    private Opportunity opportunity;

    public OpportunityEmbedding(){}

    public OpportunityEmbedding(
            Opportunity opportunity,
            float[] embedding,
            String contentHash,
            String model
    ){
        this.opportunity = opportunity;
        replace(
                embedding,
                contentHash,
                model
        );
    }

}
