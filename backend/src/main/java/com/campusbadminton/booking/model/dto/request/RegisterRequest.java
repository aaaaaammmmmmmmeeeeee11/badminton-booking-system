package com.campusbadminton.booking.model.dto.request;

import com.campusbadminton.booking.model.enums.VerificationChannel;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record RegisterRequest(
        @NotBlank(message = "登录账号不能为空")
        @Size(max = 50, message = "登录账号长度不能超过50个字符")
        String username,
        @NotBlank(message = "登录密码不能为空")
        @Size(min = 6, max = 32, message = "登录密码长度需在6到32个字符之间")
        String password,
        @NotBlank(message = "真实姓名不能为空")
        @Size(max = 50, message = "真实姓名长度不能超过50个字符")
        String realName,
        @NotBlank(message = "学号不能为空")
        @Size(max = 30, message = "学号长度不能超过30个字符")
        String studentNo,
        @NotNull(message = "注册方式不能为空")
        VerificationChannel registerChannel,
        @Pattern(regexp = "^$|^1\\d{10}$", message = "手机号格式不正确")
        String phone,
        @Email(message = "邮箱格式不正确")
        String email,
        @NotBlank(message = "验证码不能为空")
        @Pattern(regexp = "^\\d{6}$", message = "验证码格式不正确")
        String verificationCode
) {
    @AssertTrue(message = "手机号注册时必须填写手机号")
    public boolean isPhoneValidForPhoneRegister() {
        return registerChannel != VerificationChannel.PHONE || phone != null && !phone.isBlank();
    }

    @AssertTrue(message = "邮箱注册时必须填写邮箱")
    public boolean isEmailValidForEmailRegister() {
        return registerChannel != VerificationChannel.EMAIL || email != null && !email.isBlank();
    }
}
