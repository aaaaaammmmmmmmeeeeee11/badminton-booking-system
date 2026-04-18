package com.campusbadminton.booking.controller;

import com.campusbadminton.booking.common.ApiResponse;
import com.campusbadminton.booking.model.dto.request.CodeLoginRequest;
import com.campusbadminton.booking.model.dto.request.LoginRequest;
import com.campusbadminton.booking.model.dto.request.RegisterRequest;
import com.campusbadminton.booking.model.dto.request.SendVerificationCodeRequest;
import com.campusbadminton.booking.model.dto.response.LoginResponse;
import com.campusbadminton.booking.model.dto.response.UserProfileResponse;
import com.campusbadminton.booking.service.AuthService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/auth")
@RequiredArgsConstructor
public class AuthController {

    private final AuthService authService;

    @PostMapping("/verification-code/send")
    public ApiResponse<Void> sendVerificationCode(@Valid @RequestBody SendVerificationCodeRequest request) {
        authService.sendVerificationCode(request);
        return ApiResponse.success("验证码发送成功", null);
    }

    @PostMapping("/register")
    public ApiResponse<UserProfileResponse> register(@Valid @RequestBody RegisterRequest request) {
        return ApiResponse.success("注册成功", authService.register(request));
    }

    @PostMapping("/login")
    public ApiResponse<LoginResponse> login(@Valid @RequestBody LoginRequest request) {
        return ApiResponse.success("登录成功", authService.login(request));
    }

    @PostMapping("/login/code")
    public ApiResponse<LoginResponse> loginByCode(@Valid @RequestBody CodeLoginRequest request) {
        return ApiResponse.success("登录成功", authService.loginByCode(request));
    }

    @GetMapping("/me")
    public ApiResponse<UserProfileResponse> me() {
        return ApiResponse.success(authService.currentUser());
    }
}
