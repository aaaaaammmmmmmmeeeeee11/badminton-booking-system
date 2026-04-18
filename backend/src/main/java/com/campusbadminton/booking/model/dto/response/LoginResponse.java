package com.campusbadminton.booking.model.dto.response;

public record LoginResponse(
        String token,
        String tokenType,
        UserProfileResponse user
) {
}
