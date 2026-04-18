package com.campusbadminton.booking.model.dto.response;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public record RiskBookingItemResponse(
        Long bookingId,
        String bookingNo,
        Long userId,
        String userName,
        String courtName,
        LocalDate bookingDate,
        LocalTime startTime,
        LocalTime endTime,
        String status,
        String checkInStatus,
        double riskScore,
        List<String> riskTags,
        String suggestion
) {
}
