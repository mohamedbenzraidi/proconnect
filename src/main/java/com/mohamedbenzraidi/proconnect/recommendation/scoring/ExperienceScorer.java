package com.mohamedbenzraidi.proconnect.recommendation.scoring;

import com.mohamedbenzraidi.proconnect.recommendation.util.ProfileDates;
import com.mohamedbenzraidi.proconnect.profile.dto.ExperienceDto;
import com.mohamedbenzraidi.proconnect.recommendation.dto.ExperienceMatchResult;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

@Component
public class ExperienceScorer {

    private static final double DAYS_PER_MONTH = 30.0;

    public ExperienceMatchResult score(List<ExperienceDto> experiences, Integer requiredMonths){
        return score(
                experiences,
                requiredMonths,
                LocalDate.now()
        );
    }


    public ExperienceMatchResult score(List<ExperienceDto> experiences, Integer requiredMonths, LocalDate asOf){
        if(requiredMonths != null && requiredMonths < 0){
            throw new IllegalArgumentException(
                    "Required experience cannot be negative"
            );
        }

        List<DateInterval> intervals = new ArrayList<>();

        int ignoredExperiences = 0;

        if(experiences != null){
            for (ExperienceDto experience : experiences){
                DateInterval interval = toInterval(experience, asOf);

                if(interval != null){
                    intervals.add(interval);
                }else{
                    ignoredExperiences++;
                }
            }
        }

        long totalDays = calculateTotalDays(intervals);

        double totalMonths = totalDays / DAYS_PER_MONTH;

        Double score = null;

        if(requiredMonths != null){
            if(requiredMonths == 0){
                score = 100.0;
            }else {
                score = Math.min(
                        100.0,
                        (totalMonths / requiredMonths) * 100.0
                );
            }
        }


        return new ExperienceMatchResult(
                score,
                totalMonths,
                requiredMonths,
                totalDays,
                ignoredExperiences
        );
    }

    private DateInterval toInterval(ExperienceDto experience, LocalDate asOf){
        if(experience == null || experience.startDate() == null){
            return null;
        }

        try {
            LocalDate start = ProfileDates.parseStart(experience.startDate());
            LocalDate end;

            if(Boolean.TRUE.equals(experience.isCurrent())){
                end = asOf;
            } else {
                if(experience.endDate() == null || experience.endDate().isBlank()){
                    return null;
                }

                end = ProfileDates.parseEnd(experience.endDate());
            }

            if(end.isAfter(asOf)){
                end = asOf;
            }

            if (end.isBefore(start)){
                return null;
            }

            return new DateInterval(
                    start,
                    end.plusDays(1)
            );
        }catch (DateTimeParseException ex){
            return null;
        }
    }


    private long calculateTotalDays(List<DateInterval> intervals){
        if(intervals.isEmpty()){
            return 0;
        }

        intervals.sort(Comparator.comparing(DateInterval::start));

        LocalDate currentStart = intervals.getFirst().start();
        LocalDate currentEnd = intervals.getFirst().end();

        long totalDays = 0;


        for(int i = 1; i < intervals.size(); i++){
            DateInterval next = intervals.get(i);

            if(!next.start().isAfter(currentEnd)){
                if(next.end().isAfter(currentEnd)){
                    currentEnd = next.end();
                }
            }else {
                totalDays += ChronoUnit.DAYS.between(currentStart, currentEnd);

                currentStart = next.start();
                currentEnd = next.end();
            }
        }

        totalDays += ChronoUnit.DAYS.between(currentStart, currentEnd);

        return totalDays;
    }

    private record DateInterval(
            LocalDate start,
            LocalDate end
    ){}








}
