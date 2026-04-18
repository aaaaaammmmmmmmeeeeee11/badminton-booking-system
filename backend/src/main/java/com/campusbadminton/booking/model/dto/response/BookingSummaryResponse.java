package com.campusbadminton.booking.model.dto.response;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

public record BookingSummaryResponse(
        Long id,
        String bookingNo,
        Long userId,
        String userName,
        Long courtId,
        String courtNo,
        String courtName,
        LocalDate bookingDate,
        LocalTime startTime,
        LocalTime endTime,
        String status,
        String auditRemark,
        String checkInStatus,
        LocalDateTime checkInTime,
        Double aiRiskScore,
        String aiRiskTags,
        LocalDateTime createdAt
) {
}
