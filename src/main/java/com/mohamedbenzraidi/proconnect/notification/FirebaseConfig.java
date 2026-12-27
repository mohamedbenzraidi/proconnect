package com.mohamedbenzraidi.proconnect.notification;

import com.google.auth.oauth2.ServiceAccountCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.FirebaseMessaging;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

@Configuration
@ConditionalOnProperty(name = "firebase.enabled", havingValue = "true")
public class FirebaseConfig {

    @Value("${firebase.credentials.path}")
    private String credentialsPath;

    @Bean
    public FirebaseApp firebaseApp() throws IOException{
        try(var credentials = Files.newInputStream(Path.of(credentialsPath))){
            FirebaseOptions options = FirebaseOptions.builder()
                    .setCredentials(
                            ServiceAccountCredentials.fromStream(credentials)
                    )
                    .setConnectTimeout(5000)
                    .setReadTimeout(10000)
                    .build();

            return FirebaseApp.initializeApp(options);
        }


    }

    @Bean
    public FirebaseMessaging firebaseMessaging(FirebaseApp firebaseApp){
        return FirebaseMessaging.getInstance(firebaseApp);
    }
}
