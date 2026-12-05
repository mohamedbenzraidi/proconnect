package com.mohamedbenzraidi.proconnect.ai;

public interface AiClient {
    <T> T generateJson(String prompt, Class<T> responseType);

    String generateText(String prompt);
}
