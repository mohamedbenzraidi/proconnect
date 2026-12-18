package com.mohamedbenzraidi.proconnect.recommendation.util;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.*;

@Component
public class SkillNormalizer {

    private static final Map<String, String> ALIASES = Map.ofEntries(
            Map.entry("springboot", "spring boot"),
            Map.entry("spring-boot", "spring boot"),
            Map.entry("js", "javascript"),
            Map.entry("ts", "typescript"),
            Map.entry("postgres", "postgresql"),
            Map.entry("postgre sql", "postgresql"),
            Map.entry("k8s", "kubernetes"),
            Map.entry("reactjs", "react"),
            Map.entry("react.js", "react"),
            Map.entry("nodejs", "node.js"),
            Map.entry("node js", "node.js"),
            Map.entry("angularjs", "angularjs"),
            Map.entry("vuejs", "vue.js"),
            Map.entry("vue js", "vue.js"),
            Map.entry("golang", "go"),
            Map.entry("py", "python"),
            Map.entry("rest api", "rest"),
            Map.entry("rest apis", "rest"),
            Map.entry("restful api", "rest"),
            Map.entry("restful apis", "rest"),
            Map.entry("amazon web services", "aws"),
            Map.entry("google cloud platform", "gcp"),
            Map.entry("microsoft azure", "azure"),
            Map.entry("ci cd", "ci/cd"),
            Map.entry("ci-cd", "ci/cd")
    );

    public String normalize(String skill){
        if(skill == null || skill.isBlank()){
            return "";
        }

        String normalized = Normalizer.normalize(skill,Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT)
                .strip()
                .replaceAll("\\s+", " ");

        return ALIASES.getOrDefault(
                normalized,
                normalized
        );
    }

    public Set<String> normalizeAll(Collection<String> skills){
        Set<String> normalizedSkills = new LinkedHashSet<>();

        if(skills == null){
            return normalizedSkills;
        }

        for(String skill : skills){
            String normalized = normalize(skill);

            if(!normalized.isBlank()){
                normalizedSkills.add(normalized);
            }
        }

        return normalizedSkills;
    }

    public Set<String> parseSkills(String skills){
        if(skills == null || skills.isBlank()){
            return new LinkedHashSet<>();
        }


        return normalizeAll(
                Arrays.asList(skills.split("[,;\\r\\n]+"))
        );


    }


}
