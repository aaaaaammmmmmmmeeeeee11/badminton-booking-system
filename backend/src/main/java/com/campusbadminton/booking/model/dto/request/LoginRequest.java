package com.campusbadminton.booking.model.dto.request;

import jakarta.validation.constraints.NotBlank;

public record LoginRequest(
        @NotBlank(message = "登录标识不能为空")
        String identifier,
        @NotBlank(message = "密码不能为空")
        String password
) {
}
