package com.campusbadminton.booking.model.dto.response;

import java.util.List;

public record ReviewAssistItemResponse(
        Long bookingId,
        String bookingNo,
        String userName,
        String courtName,
        String suggestedDecision,
        double priorityScore,
        boolean defaultSelected,
        List<String> reasons,
        List<AlternativeSlotResponse> alternativeSlots
) {
}
