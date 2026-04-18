package com.campusbadminton.booking.model.dto.response;

public record UserProfileResponse(
        Long id,
        String username,
        String realName,
        String role,
        String studentNo,
        String phone,
        String email,
        Integer status
) {
}
