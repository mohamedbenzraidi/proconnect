package com.mohamedbenzraidi.proconnect.profile.avatar;

import com.mohamedbenzraidi.proconnect.profile.dto.ProfileDto;
import com.mohamedbenzraidi.proconnect.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.util.UUID;

@RestController
@RequestMapping("/api/v1")
@RequiredArgsConstructor
public class AvatarController {

    private final AvatarService avatarService;

    @PostMapping(path = "/profile/me/avatar", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<ProfileDto> upload(@RequestPart("photo") MultipartFile photo, @AuthenticationPrincipal User user) throws IOException {
        return ResponseEntity.ok(avatarService.save(user, photo.getBytes()));
    }

    @DeleteMapping("/profile/me/avatar")
    public ResponseEntity<ProfileDto> remove(@AuthenticationPrincipal User user) {
        return ResponseEntity.ok(avatarService.remove(user));
    }

    @GetMapping("/avatars/{userId}")
    public ResponseEntity<byte[]> find(@PathVariable UUID userId) {
        return ResponseEntity.ok()
                .contentType(MediaType.IMAGE_JPEG)
                .cacheControl(CacheControl.noCache().cachePrivate())
                .body(avatarService.find(userId));
    }
}
