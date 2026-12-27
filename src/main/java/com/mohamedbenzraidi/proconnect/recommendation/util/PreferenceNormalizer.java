package com.mohamedbenzraidi.proconnect.recommendation.util;

import org.springframework.stereotype.Component;

import java.text.Normalizer;
import java.util.Arrays;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

@Component
public class PreferenceNormalizer {

    private static final Map<String, String> LOCATION_ALIASES =
            Map.ofEntries(
                    Map.entry("casa", "casablanca"),
                    Map.entry("tanger", "tangier"),
                    Map.entry("fes", "fez"),
                    Map.entry("marrakesh", "marrakech"),
                    Map.entry("al-hoceima", "al hoceima")
            );

    private static final Set<String> STOP_WORDS = Set.of(
            "a", "an", "the", "and",
            "of", "for", "in", "to",
            "de", "du", "des", "le",
            "la", "les", "et", "en"
    );

    public String normalize(String value){
        if(value == null || value.isBlank()){
            return "";
        }

        return Normalizer.normalize(value, Normalizer.Form.NFD)
                .replaceAll("\\p{M}+", "")
                .toLowerCase(Locale.ROOT)
                .strip()
                .replaceAll("\\s+", " ");
    }

    public String normalizedLocation(String location){
        String normalized = normalize(location);

        return LOCATION_ALIASES.getOrDefault(normalized, normalized);
    }

    public Set<String> tokenize(String value){
        String normalized = normalize(value);

        return Arrays.stream(
                normalized.split("[^\\p{L}\\p{N}+#]+")
        )
                .filter(token -> !token.isBlank())
                .filter(token -> !STOP_WORDS.contains(token))
                .collect(Collectors.toSet());

    }

}
