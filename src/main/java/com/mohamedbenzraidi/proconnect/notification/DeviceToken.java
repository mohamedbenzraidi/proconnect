package com.mohamedbenzraidi.proconnect.notification;

import com.mohamedbenzraidi.proconnect.user.User;
import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "device_tokens",
        indexes = {
                @Index(
                        name = "idx_device_token_user",
                        columnList = "user_id"
                )
        }
)
@Getter
@Setter
@NoArgsConstructor
public class DeviceToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "userId", nullable = false)
    private User user;

    @Column(nullable = false, unique = true, length = 2048)
    private String token;

    @Column(nullable = false)
    private Instant updatedAt;

    public DeviceToken(User user, String token){
        this.user = user;
        this.token = token;
        this.updatedAt = Instant.now();
    }


}
