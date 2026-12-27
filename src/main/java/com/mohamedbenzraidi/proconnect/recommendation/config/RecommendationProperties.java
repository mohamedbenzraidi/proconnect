package com.mohamedbenzraidi.proconnect.recommendation.config;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import lombok.Getter;
import lombok.Setter;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;
import org.springframework.validation.annotation.Validated;

@Component
@ConfigurationProperties(prefix = "recommendation.weights")
@Validated
@Getter
@Setter
public class RecommendationProperties {

    @Min(0)
    @Max(100)
    private int skills = 40;

    @Min(0)
    @Max(100)
    private int experience = 15;

    @Min(0)
    @Max(100)
    private int education = 10;

    @Min(0)
    @Max(100)
    private int preferences = 10;

    @Min(0)
    @Max(100)
    private int semantic = 25;

    @AssertTrue(message = "At least one recommendation weight must be positive")
    public boolean isValidWeightConfiguration(){
        return skills + experience + education + preferences > 0;
    }

    public int totalWeight(){
        return skills + experience + education + preferences;
    }

    public int hybridTotalWeight(){
        return totalWeight() + semantic;
    }




}
