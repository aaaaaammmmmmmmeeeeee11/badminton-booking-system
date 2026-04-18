package com.campusbadminton.booking.model.dto.response;

public record StatsOverviewResponse(
        long totalCount,
        long pendingCount,
        long approvedCount,
        long rejectedCount,
        long cancelledCount,
        long activeCourtCount
) {
}
