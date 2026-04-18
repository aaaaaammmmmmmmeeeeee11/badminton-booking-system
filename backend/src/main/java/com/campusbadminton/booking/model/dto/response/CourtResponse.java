package com.campusbadminton.booking.model.dto.response;

import java.util.List;

public record CourtResponse(
        Long id,
        String courtNo,
        String courtName,
        String courtType,
        String location,
        Integer openStatus,
        String description,
        List<String> occupiedSlots
) {
}
