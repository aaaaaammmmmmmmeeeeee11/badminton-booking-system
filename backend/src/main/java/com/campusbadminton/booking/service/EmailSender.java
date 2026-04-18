package com.campusbadminton.booking.service;

public interface EmailSender {

    void sendVerificationCode(String email, String code, long expireSeconds);
}
