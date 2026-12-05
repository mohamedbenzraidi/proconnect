package com.mohamedbenzraidi.proconnect.opportunity.dto;

import com.mohamedbenzraidi.proconnect.opportunity.ApplicationStatus;
import jakarta.validation.constraints.NotNull;

public record UpdateApplicationStatusRequestDTO(
        @NotNull(message = "Le statut d'application est obligatoire.")
        ApplicationStatus status
) {}
