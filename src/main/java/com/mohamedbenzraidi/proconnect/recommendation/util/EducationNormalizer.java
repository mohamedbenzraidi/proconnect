package com.mohamedbenzraidi.proconnect.recommendation.util;

import com.mohamedbenzraidi.proconnect.opportunity.EducationLevel;
import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Locale;
import java.util.Map;

@Component
public class EducationNormalizer {

    private static final Map<String, EducationLevel> DEGREE_ALIASES =
            Map.ofEntries(

                    Map.entry("high school", EducationLevel.HIGH_SCHOOL),
                    Map.entry("baccalaureat", EducationLevel.HIGH_SCHOOL),
                    Map.entry("bac", EducationLevel.HIGH_SCHOOL),

                    Map.entry("associate", EducationLevel.ASSOCIATE),
                    Map.entry("associate degree", EducationLevel.ASSOCIATE),
                    Map.entry("bts", EducationLevel.ASSOCIATE),
                    Map.entry("dut", EducationLevel.ASSOCIATE),

                    Map.entry("bachelor", EducationLevel.BACHELOR),
                    Map.entry("bachelor's degree", EducationLevel.BACHELOR),
                    Map.entry("bachelor degree", EducationLevel.BACHELOR),
                    Map.entry("licence", EducationLevel.BACHELOR),
                    Map.entry("licence professionnelle", EducationLevel.BACHELOR),

                    Map.entry("master", EducationLevel.MASTER),
                    Map.entry("master's degree", EducationLevel.MASTER),
                    Map.entry("master degree", EducationLevel.MASTER),

                    Map.entry("engineering degree", EducationLevel.ENGINEERING_DEGREE),
                    Map.entry("diplome d'ingenieur", EducationLevel.ENGINEERING_DEGREE),
                    Map.entry("diplome d'ingenieur d'etat", EducationLevel.ENGINEERING_DEGREE),
                    Map.entry("ingenieur d'etat", EducationLevel.ENGINEERING_DEGREE),
                    Map.entry("cycle ingenieur", EducationLevel.ENGINEERING_DEGREE),

                    Map.entry("phd", EducationLevel.DOCTORATE),
                    Map.entry("doctorate", EducationLevel.DOCTORATE),
                    Map.entry("doctorat", EducationLevel.DOCTORATE)
            );

    private static final Map<String, String> FIELD_ALIASES =
            Map.ofEntries(

                    Map.entry("genie logiciel", "software engineering"),
                    Map.entry("software development", "software engineering"),

                    Map.entry("informatique", "computer science"),
                    Map.entry("sciences informatiques", "computer science"),

                    Map.entry("genie informatique", "computer engineering"),

                    Map.entry("intelligence artificielle", "artificial intelligence"),
                    Map.entry("ai", "artificial intelligence"),

                    Map.entry("science des donnees", "data science"),

                    Map.entry("securite informatique", "cybersecurity"),
                    Map.entry("information security", "cybersecurity"),
                    Map.entry("cyber security", "cybersecurity"),
                    Map.entry("cybersecurite", "cybersecurity"),

                    Map.entry("genie mecanique", "mechanical engineering"),
                    Map.entry("genie civil", "civil engineering")
            );

    public EducationLevel normalizeDegree(String degree){
        return DEGREE_ALIASES.get(normalize(degree));
    }

    public String normalizeField(String field){
        String normalized = normalize(field);

        return FIELD_ALIASES.getOrDefault(
                normalized,
                normalized
        );
    }

    private String normalize(String value){
        if(value == null || value.isBlank()){
            return "";
        }

        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .replace("’", "'")
                .strip()
                .replaceAll("\\s+", " ");
    }



}
