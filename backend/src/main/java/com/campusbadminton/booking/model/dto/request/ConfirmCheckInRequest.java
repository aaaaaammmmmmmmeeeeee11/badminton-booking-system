package com.campusbadminton.booking.model.dto.request;

import jakarta.validation.constraints.NotBlank;

public record ConfirmCheckInRequest(
        @NotBlank(message = "签到令牌不能为空") String token
) {
}
