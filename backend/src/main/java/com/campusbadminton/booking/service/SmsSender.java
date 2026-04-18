package com.campusbadminton.booking.service;

public interface SmsSender {

    void sendVerificationCode(String phone, String code);

    void validateVerificationCode(String phone, String code);
}
