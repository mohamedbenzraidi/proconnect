package com.mohamedbenzraidi.proconnect.notification.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record DeviceTokenRequest(
        @NotBlank
        @Size(max = 2048)
        String token
) {}
