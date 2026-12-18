package com.mohamedbenzraidi.proconnect.opportunity;

import com.mohamedbenzraidi.proconnect.opportunity.dto.ApplicationDTO;
import com.mohamedbenzraidi.proconnect.opportunity.dto.CreateOpportunityRequest;
import com.mohamedbenzraidi.proconnect.opportunity.dto.OpportunityDto;
import com.mohamedbenzraidi.proconnect.opportunity.dto.UpdateApplicationStatusRequestDTO;
import com.mohamedbenzraidi.proconnect.user.User;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.security.Principal;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1/opportunities")
public class OpportunityController {

    private final OpportunityService opportunityService;

    public OpportunityController(OpportunityService opportunityService) {
        this.opportunityService = opportunityService;
    }

    @GetMapping
    public ResponseEntity<List<OpportunityDto>> getAllOpportunities() {
        return ResponseEntity.ok(opportunityService.findAll());
    }

    @PostMapping
    public ResponseEntity<OpportunityDto> createOpportunity(@Valid @RequestBody CreateOpportunityRequest request, @AuthenticationPrincipal User user) {
        return ResponseEntity.status(HttpStatus.CREATED).body(opportunityService.create(request, user.getEmail()));
    }

    @PostMapping("/{id}/apply")
    public ResponseEntity<ApplicationDTO> apply(@PathVariable UUID id, Principal principal) {
        return ResponseEntity.status(HttpStatus.CREATED).body(opportunityService.apply(id, principal.getName()));
    }

    @GetMapping("/my-applications")
    public ResponseEntity<List<ApplicationDTO>> getMyApplications(Principal principal){
        return ResponseEntity.ok(opportunityService.getMyApplications(principal.getName()));
    }


    @GetMapping("/{id}/applications")
    public ResponseEntity<List<ApplicationDTO>> getApplications(@PathVariable UUID id, @AuthenticationPrincipal User user){
        return ResponseEntity.ok(opportunityService.getApplicationsForOpportunity(id, user.getEmail()));
    }

    @PatchMapping("/applications/{id}/status")
    public ResponseEntity<ApplicationDTO> updateApplicationStatus(@PathVariable UUID id, @Valid @RequestBody UpdateApplicationStatusRequestDTO request, @AuthenticationPrincipal User user){
        return ResponseEntity.ok(opportunityService.updateApplicationStatus(id, request.status(), user.getEmail()));
    }
}