package com.campusbadminton.booking.model.dto.request;

import com.campusbadminton.booking.model.enums.VerificationChannel;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record CodeLoginRequest(
        @NotNull(message = "验证码登录渠道不能为空")
        VerificationChannel channel,
        @NotBlank(message = "手机号或邮箱不能为空")
        String target,
        @NotBlank(message = "验证码不能为空")
        @Pattern(regexp = "^\\d{6}$", message = "验证码格式不正确")
        String verificationCode
) {
}
