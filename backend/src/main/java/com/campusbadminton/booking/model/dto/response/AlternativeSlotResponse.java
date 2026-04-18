package com.campusbadminton.booking.model.dto.response;

import java.time.LocalDate;
import java.time.LocalTime;

public record AlternativeSlotResponse(
        Long courtId,
        String courtNo,
        String courtName,
        LocalDate bookingDate,
        LocalTime startTime,
        LocalTime endTime,
        double score
) {
}
