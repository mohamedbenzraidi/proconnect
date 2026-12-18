package com.mohamedbenzraidi.proconnect.opportunity;

import com.mohamedbenzraidi.proconnect.user.User;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "opportunities")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Opportunity {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(nullable = false)
    private String title;

    @Column(nullable = false)
    private String organization;

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(nullable = false)
    private String location;

    @Column(name = "employment_type", nullable = false)
    private String employmentType; // STAGE, CDI, FREELANCE

    @Column(name = "required_skills")
    private String requiredSkills;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "recruiter_id", nullable = false)
    private User recruiter;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "min_experience_months")
    private Integer minExperienceMonths;

    @Enumerated(EnumType.STRING)
    @Column(name = "required_education_level")
    private EducationLevel requiredEducationLevel;

    @Column(name = "required_field_of_study")
    private String requiredFieldOfStudy;

    @Enumerated(EnumType.STRING)
    @Column(name = "work_arrangement")
    private WorkArrangement workArrangement;

    @Column(name = "preferred_skills", length = 1000)
    private String preferredSkills;

    @Column(name = "expires_at")
    private Instant expiresAt;

    @Column(name = "closed_at")
    private Instant closedAt;



    public Opportunity(String title, String organization, String description, String location, String employmentType, String requiredSkills, User recruiter) {
        this.title = title;
        this.organization = organization;
        this.description = description;
        this.location = location;
        this.employmentType = employmentType;
        this.requiredSkills = requiredSkills;
        this.recruiter = recruiter;
        this.createdAt = Instant.now();
    }

    public boolean isOpen(){
        return closedAt == null && (expiresAt == null || expiresAt.isAfter(Instant.now()));
    }
}