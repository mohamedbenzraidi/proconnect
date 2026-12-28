package com.mohamedbenzraidi.proconnect.profile.avatar;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.util.UUID;

/** Photo de profil, toujours un JPEG carré produit par {@link AvatarService}. Table à part : les profils se lisent sans elle. */
@Entity
@Table(name = "avatars")
@Getter
@NoArgsConstructor
public class Avatar {

    public static final int MAX_BYTES = 500_000;

    @Id
    @Column(name = "user_id")
    private UUID userId;

    @Column(nullable = false, length = MAX_BYTES)
    private byte[] image;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    public Avatar(UUID userId, byte[] image) {
        this.userId = userId;
        this.image = image;
        this.updatedAt = Instant.now();
    }
}
