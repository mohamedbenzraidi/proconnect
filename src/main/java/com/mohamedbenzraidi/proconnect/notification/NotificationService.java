package com.mohamedbenzraidi.proconnect.notification;

import com.google.firebase.messaging.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class NotificationService {

    private final ObjectProvider<FirebaseMessaging> firebaseMessagingProvider;
    private final DeviceTokenRepository deviceTokenRepository;
    private final DeviceTokenService deviceTokenService;


    /** Canal affiché dans les réglages Android ; les messages d'une même conversation se remplacent au lieu de s'empiler. */
    private static AndroidNotification androidNotification(NotificationType type, Map<String, String> data) {
        String channel = switch (type) {
            case NEW_MESSAGE -> "messages";
            case CONNECTION_REQUEST, CONNECTION_ACCEPTED -> "network";
            case NEW_APPLICATION, APPLICATION_ACCEPTED, APPLICATION_REJECTED -> "applications";
        };
        AndroidNotification.Builder builder = AndroidNotification.builder().setChannelId(channel);
        if (data.containsKey("conversationId")) {
            builder.setTag(data.get("conversationId"));
        }
        return builder.build();
    }

    public void sendToUser(String recipientEmail, NotificationType type, String title, String body, Map<String, String> data){
        FirebaseMessaging firebaseMessaging = firebaseMessagingProvider.getIfAvailable();
        if(firebaseMessaging == null){
            log.debug("Firebase disabled, notification {} skipped", type);
            return;
        }

        var tokens = deviceTokenRepository.findTokensByUserEmail(recipientEmail);

        for(String token : tokens){
            Message message = Message.builder()
                    .setToken(token)
                    .setNotification(
                            Notification.builder()
                                    .setTitle(title)
                                    .setBody(body)
                                    .build()
                    )
                    .setAndroidConfig(
                            AndroidConfig.builder()
                                    .setPriority(AndroidConfig.Priority.HIGH)
                                    .setNotification(androidNotification(type, data))
                                    .build()
                    )
                    .putAllData(data)
                    .putData("type", type.name())
                    .build();

            try{
                firebaseMessaging.send(message);
            } catch (FirebaseMessagingException e) {
                if(e.getMessagingErrorCode() == MessagingErrorCode.UNREGISTERED){
                    deviceTokenService.removeInvalidToken(token);
                }else {
                    log.warn(
                            "Push notification failed: {}",
                            e.getMessagingErrorCode()
                    );
                }
            }
        }
    }


}
