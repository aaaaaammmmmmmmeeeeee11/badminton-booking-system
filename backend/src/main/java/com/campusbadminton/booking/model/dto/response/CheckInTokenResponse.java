package com.campusbadminton.booking.model.dto.response;

import java.time.LocalDateTime;

public record CheckInTokenResponse(
        Long bookingId,
        String bookingNo,
        String token,
        long expiresInSeconds,
        LocalDateTime allowedStartAt,
        LocalDateTime allowedEndAt
) {
}
