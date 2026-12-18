package com.mohamedbenzraidi.proconnect.ai.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AiChatRequest(@NotBlank @Size(max = 5000) String message) {}
