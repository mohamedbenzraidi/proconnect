package com.mohamedbenzraidi.proconnect.recommendation.util;

import java.util.HashSet;
import java.util.Set;

public class SimilarityUtils {

    private SimilarityUtils(){}

    public static Double jaccard(Set<String> first, Set<String> second){
        if(first.isEmpty() || second.isEmpty()) return null;

        Set<String> intersection = new HashSet<>(first);
        intersection.retainAll(second);

        Set<String> union = new HashSet<>(first);
        union.addAll(second);

        return 100.0 * intersection.size() / union.size();
    }

    public static Double cosine(float[] first, float[] second){
        if(first == null || second == null || first.length == 0 || first.length != second.length){
            return null;
        }

        double dotProduct = 0;
        double normFirst = 0;
        double normSecond = 0;

        for(int i = 0; i < first.length; i++){
            if(!Float.isFinite(first[i]) || !Float.isFinite(second[i])){
                return null;
            }

            double a = first[i];
            double b = second[i];

            dotProduct += a * b;
            normFirst += a * a;
            normSecond += b * b;
        }

        if(normFirst == 0 || normSecond == 0){
            return null;
        }

        double similarity = dotProduct / (Math.sqrt(normFirst) * Math.sqrt(normSecond));

        return  Math.max(0, Math.min(1, similarity)) * 100;
    }

    public static Double weighted(Double first, double firstWeight, Double second, double secondWeight){
        if (first == null) return second;
        if (second == null) return first;

        return (first * firstWeight + second * secondWeight) / (firstWeight + secondWeight);
    }

    public static double round(double value){
        return Math.round(value * 100.0) / 100.0;
    }


}
