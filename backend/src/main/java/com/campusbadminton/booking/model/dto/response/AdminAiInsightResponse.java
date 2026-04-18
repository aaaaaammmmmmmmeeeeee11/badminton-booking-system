package com.campusbadminton.booking.model.dto.response;

import java.util.List;

public record AdminAiInsightResponse(
        List<String> peakSlots,
        List<String> hotCourts,
        List<String> riskWindows,
        String summary
) {
}
