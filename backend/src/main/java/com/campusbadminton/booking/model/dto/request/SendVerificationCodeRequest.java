package com.campusbadminton.booking.model.dto.request;

import com.campusbadminton.booking.model.enums.VerificationChannel;
import com.campusbadminton.booking.model.enums.VerificationScene;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

public record SendVerificationCodeRequest(
        @NotNull(message = "验证码场景不能为空")
        VerificationScene scene,
        @NotNull(message = "验证码渠道不能为空")
        VerificationChannel channel,
        @NotBlank(message = "手机号或邮箱不能为空")
        String target
) {
}
