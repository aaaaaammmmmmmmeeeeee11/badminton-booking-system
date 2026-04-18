package com.campusbadminton.booking.service;

import com.campusbadminton.booking.common.exception.BusinessException;
import com.campusbadminton.booking.config.AppMailProperties;
import jakarta.mail.internet.MimeMessage;
import java.nio.charset.StandardCharsets;
import lombok.RequiredArgsConstructor;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class SmtpEmailSender implements EmailSender {

    private final JavaMailSender javaMailSender;
    private final AppMailProperties mailProperties;

    @Override
    public void sendVerificationCode(String email, String code, long expireSeconds) {
        if (mailProperties.fromAddress() == null || mailProperties.fromAddress().isBlank()) {
            throw new BusinessException("MAIL_NOT_CONFIGURED", "邮件服务未配置，暂时无法发送验证码");
        }
        try {
            MimeMessage message = javaMailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, StandardCharsets.UTF_8.name());
            helper.setTo(email);
            helper.setFrom(mailProperties.fromAddress(), mailProperties.fromName());
            helper.setSubject(mailProperties.subjectPrefix() + " 验证码");
            helper.setText(buildMailContent(code, expireSeconds), false);
            javaMailSender.send(message);
        } catch (Exception ex) {
            throw new BusinessException("MAIL_SEND_FAILED", "邮件验证码发送失败，请稍后重试");
        }
    }

    private String buildMailContent(String code, long expireSeconds) {
        long expireMinutes = Math.max(1, expireSeconds / 60);
        return """
                您正在使用校园羽毛球场预约管理系统。

                本次验证码为：%s
                有效期：%d 分钟

                如非本人操作，请忽略此邮件。
                """.formatted(code, expireMinutes);
    }
}
