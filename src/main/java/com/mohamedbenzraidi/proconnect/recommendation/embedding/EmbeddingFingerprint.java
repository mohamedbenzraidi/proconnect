package com.mohamedbenzraidi.proconnect.recommendation.embedding;

import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;

@Component
public class EmbeddingFingerprint {

    private static final String TASK_TYPE = "SEMANTIC_SIMILARITY";

    public String generate(String text, String model, int dimensions){
        String content = String.join(
                "\n",
                EmbeddingTextBuilder.TEXT_VERSION,
                model,
                String.valueOf(dimensions),
                TASK_TYPE,
                text
        );

        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");

            byte[] hash = digest.digest(content.getBytes(StandardCharsets.UTF_8));

            return HexFormat.of().formatHex(hash);
        }catch (NoSuchAlgorithmException e){
            throw new IllegalStateException(
                    "SHA-256 algorithm unavailable",
                    e
            );
        }
    }



}
