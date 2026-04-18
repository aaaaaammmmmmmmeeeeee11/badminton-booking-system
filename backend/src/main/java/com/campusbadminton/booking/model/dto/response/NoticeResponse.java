package com.campusbadminton.booking.model.dto.response;

import java.time.LocalDateTime;

public record NoticeResponse(
        Long id,
        Long bookingId,
        String noticeTitle,
        String noticeContent,
        Integer isRead,
        LocalDateTime createdAt
) {
}
