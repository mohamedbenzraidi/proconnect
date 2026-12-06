package com.mohamedbenzraidi.proconnect.notification;

import com.mohamedbenzraidi.proconnect.notification.dto.DeviceTokenRequest;
import com.mohamedbenzraidi.proconnect.user.User;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/devices")
@RequiredArgsConstructor
public class DeviceTokenController {

    private final DeviceTokenService deviceTokenService;

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void register(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody DeviceTokenRequest request
    ){
        deviceTokenService.register(user, request.token());
    }

    @PostMapping("/unregister")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unregister(
            @AuthenticationPrincipal User user,
            @Valid @RequestBody DeviceTokenRequest request
    ){
        deviceTokenService.unregister(user, request.token());
    }


}
