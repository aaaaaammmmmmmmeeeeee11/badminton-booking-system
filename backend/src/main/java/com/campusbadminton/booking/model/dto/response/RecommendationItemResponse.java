package com.campusbadminton.booking.model.dto.response;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record RecommendationItemResponse(
        Long courtId,
        String courtNo,
        String courtName,
        LocalDate bookingDate,
        LocalTime startTime,
        LocalTime endTime,
        double score,
        double successProbability,
        double conflictRisk,
        List<String> reasons
) {
}
