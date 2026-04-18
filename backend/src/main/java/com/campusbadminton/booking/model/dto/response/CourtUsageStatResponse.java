package com.campusbadminton.booking.model.dto.response;

public record CourtUsageStatResponse(
        Long courtId,
        String courtNo,
        String courtName,
        Long usageCount
) {
}
