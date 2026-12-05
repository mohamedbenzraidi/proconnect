package com.mohamedbenzraidi.proconnect.connection.dto;

import com.mohamedbenzraidi.proconnect.user.User;
import java.util.UUID;

public record UserSearchDto(
        UUID id,
        String firstName,
        String lastName,
        String email,
        String role,
        String headline,
        String location,
        String avatarUrl,
        String connectionStatus
) {
    public static UserSearchDto fromEntity(User user,  String headline, String location, String avatarUrl, String connectionStatus) {
        return new UserSearchDto(
                user.getId(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getRole().name(),
                headline,
                location,
                avatarUrl,
                connectionStatus
        );
    }
}