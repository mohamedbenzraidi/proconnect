package com.mohamedbenzraidi.proconnect.auth;

import com.mohamedbenzraidi.proconnect.user.User;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

/** Compte connecté. Hors de {@code /auth/**}, dont toutes les routes sont publiques. */
@RestController
@RequestMapping("/api/v1/account")
@RequiredArgsConstructor
public class AccountController {

    private final AuthService authService;
    private final AccountDeletionService deletionService;

    @PutMapping("/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void changePassword(@AuthenticationPrincipal User user, @Valid @RequestBody ChangePasswordRequest request) {
        authService.changePassword(user.getId(), request);
    }

    /** POST et non DELETE : le mot de passe voyage dans le corps de la requête. */
    @PostMapping("/delete")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void delete(@AuthenticationPrincipal User user, @Valid @RequestBody DeleteAccountRequest request) {
        deletionService.delete(user.getId(), request.password());
    }
}
