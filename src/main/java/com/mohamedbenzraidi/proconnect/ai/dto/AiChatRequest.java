package com.mohamedbenzraidi.proconnect.ai.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

/** {@code history} : échanges précédents, facultatifs, du plus ancien au plus récent. Rien n'est stocké côté serveur. */
public record AiChatRequest(
        @NotBlank @Size(max = 5000) String message,
        @Size(max = 10) List<@NotNull @Valid Exchange> history
) {
    public AiChatRequest {
        if (history == null) history = List.of();
    }

    public record Exchange(
            @NotBlank @Size(max = 5000) String question,
            @NotBlank @Size(max = 10000) String reply
    ) {}
}
