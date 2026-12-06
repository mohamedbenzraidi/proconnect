package com.mohamedbenzraidi.proconnect.notification;

import com.mohamedbenzraidi.proconnect.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class DeviceTokenService {

    private final DeviceTokenRepository deviceTokenRepository;

    @Transactional
    public void register(User user, String token){
        DeviceToken deviceToken = deviceTokenRepository.findByToken(token)
                .orElseGet(() -> new DeviceToken(user, token));

        deviceToken.setUser(user);
        deviceToken.setUpdatedAt(Instant.now());

        deviceTokenRepository.save(deviceToken);
    }

    @Transactional
    public void unregister(User user, String token){
        deviceTokenRepository.deleteByTokenAndUser_Id(token, user.getId());
    }

    @Transactional
    public void removeInvalidToken(String token){
        deviceTokenRepository.deleteByToken(token);
    }

}
