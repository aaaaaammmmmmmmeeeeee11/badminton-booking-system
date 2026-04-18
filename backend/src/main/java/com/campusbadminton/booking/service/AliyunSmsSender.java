package com.campusbadminton.booking.service;

import com.aliyun.dypnsapi20170525.Client;
import com.aliyun.dypnsapi20170525.models.CheckSmsVerifyCodeRequest;
import com.aliyun.dypnsapi20170525.models.CheckSmsVerifyCodeResponse;
import com.aliyun.dypnsapi20170525.models.CheckSmsVerifyCodeResponseBody;
import com.aliyun.dypnsapi20170525.models.SendSmsVerifyCodeRequest;
import com.aliyun.dypnsapi20170525.models.SendSmsVerifyCodeResponse;
import com.aliyun.dypnsapi20170525.models.SendSmsVerifyCodeResponseBody;
import com.aliyun.tea.TeaException;
import com.aliyun.teaopenapi.models.Config;
import com.campusbadminton.booking.common.exception.BusinessException;
import com.campusbadminton.booking.config.AliyunSmsProperties;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class AliyunSmsSender implements SmsSender {

    private static final String DEFAULT_ENDPOINT = "dypnsapi.aliyuncs.com";
    private static final String DEFAULT_REGION_ID = "ap-southeast-1";
    private static final String DEFAULT_COUNTRY_CODE = "86";
    private static final int DEFAULT_CODE_LENGTH = 6;
    private static final int DEFAULT_VALID_TIME_SECONDS = 300;
    private static final int DEFAULT_INTERVAL_SECONDS = 60;
    private static final int DEFAULT_DUPLICATE_POLICY = 1;
    private static final int DEFAULT_CODE_TYPE = 1;
    private static final String DEFAULT_MIN_VALUE = "5";

    private final AliyunSmsProperties smsProperties;

    @Override
    public void sendVerificationCode(String phone, String code) {
        assertConfigured();
        try {
            SendSmsVerifyCodeRequest request = new SendSmsVerifyCodeRequest()
                    .setPhoneNumber(phone)
                    .setSignName(smsProperties.signName())
                    .setTemplateCode(smsProperties.templateCode())
                    .setTemplateParam(buildTemplateParamJson(code))
                    .setCountryCode(defaultIfBlank(smsProperties.countryCode(), DEFAULT_COUNTRY_CODE))
                    .setCodeLength(asLong(defaultIfNull(smsProperties.codeLength(), DEFAULT_CODE_LENGTH)))
                    .setValidTime(asLong(defaultIfNull(smsProperties.validTimeSeconds(), DEFAULT_VALID_TIME_SECONDS)))
                    .setInterval(asLong(defaultIfNull(smsProperties.intervalSeconds(), DEFAULT_INTERVAL_SECONDS)))
                    .setDuplicatePolicy(asLong(defaultIfNull(smsProperties.duplicatePolicy(), DEFAULT_DUPLICATE_POLICY)))
                    .setCodeType(asLong(defaultIfNull(smsProperties.codeType(), DEFAULT_CODE_TYPE)))
                    .setReturnVerifyCode(Boolean.TRUE.equals(smsProperties.returnVerifyCode()))
                    .setAutoRetry(asLong(Boolean.FALSE.equals(smsProperties.autoRetry()) ? 0 : 1));

            if (!isBlank(smsProperties.schemeName())) {
                request.setSchemeName(smsProperties.schemeName());
            }

            SendSmsVerifyCodeResponse response = createClient().sendSmsVerifyCodeWithOptions(
                    request,
                    new com.aliyun.teautil.models.RuntimeOptions()
            );
            SendSmsVerifyCodeResponseBody body = response.getBody();
            if (body == null || !Boolean.TRUE.equals(body.getSuccess()) || !"OK".equalsIgnoreCase(body.getCode())) {
                throw new BusinessException(
                        "SMS_SEND_FAILED",
                        body == null ? "短信验证码发送失败，请稍后重试" : safeMessage(body.getMessage(), "短信验证码发送失败，请稍后重试")
                );
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (TeaException ex) {
            throw mapTeaException(ex, "SMS_SEND_FAILED");
        } catch (Exception ex) {
            throw new BusinessException("SMS_SEND_FAILED", "短信验证码发送失败，请稍后重试");
        }
    }

    @Override
    public void validateVerificationCode(String phone, String code) {
        assertConfigured();
        try {
            CheckSmsVerifyCodeRequest request = new CheckSmsVerifyCodeRequest()
                    .setPhoneNumber(phone)
                    .setVerifyCode(code)
                    .setCountryCode(defaultIfBlank(smsProperties.countryCode(), DEFAULT_COUNTRY_CODE))
                    .setCaseAuthPolicy(1L);

            if (!isBlank(smsProperties.schemeName())) {
                request.setSchemeName(smsProperties.schemeName());
            }

            CheckSmsVerifyCodeResponse response = createClient().checkSmsVerifyCodeWithOptions(
                    request,
                    new com.aliyun.teautil.models.RuntimeOptions()
            );
            CheckSmsVerifyCodeResponseBody body = response.getBody();
            if (body == null || !Boolean.TRUE.equals(body.getSuccess()) || !"OK".equalsIgnoreCase(body.getCode())) {
                throw new BusinessException(
                        "VERIFICATION_CODE_INVALID",
                        body == null ? "短信验证码校验失败" : safeMessage(body.getMessage(), "短信验证码校验失败")
                );
            }
            CheckSmsVerifyCodeResponseBody.CheckSmsVerifyCodeResponseBodyModel model = body.getModel();
            if (model == null || !"PASS".equalsIgnoreCase(model.getVerifyResult())) {
                throw new BusinessException("VERIFICATION_CODE_INVALID", "短信验证码错误或已失效");
            }
        } catch (BusinessException ex) {
            throw ex;
        } catch (TeaException ex) {
            throw mapTeaException(ex, "VERIFICATION_CODE_INVALID");
        } catch (Exception ex) {
            throw new BusinessException("VERIFICATION_CODE_INVALID", "短信验证码校验失败");
        }
    }

    private Client createClient() throws Exception {
        Config config = new Config()
                .setAccessKeyId(smsProperties.accessKeyId())
                .setAccessKeySecret(smsProperties.accessKeySecret());
        config.setRegionId(defaultIfBlank(smsProperties.regionId(), DEFAULT_REGION_ID));
        config.setEndpoint(defaultIfBlank(smsProperties.endpoint(), DEFAULT_ENDPOINT));
        return new Client(config);
    }

    private void assertConfigured() {
        if (isBlank(smsProperties.accessKeyId())
                || isBlank(smsProperties.accessKeySecret())
                || isBlank(smsProperties.signName())
                || isBlank(smsProperties.templateCode())) {
            throw new BusinessException("SMS_NOT_CONFIGURED", "阿里云短信认证未完成配置，暂时无法发送验证码");
        }
    }

    private String buildTemplateParamJson(String code) {
        String min = String.valueOf(Math.max(1, defaultIfNull(smsProperties.validTimeSeconds(), DEFAULT_VALID_TIME_SECONDS) / 60));
        if (smsProperties.templateParamJson() != null && smsProperties.templateParamJson().contains("##code##")) {
            return smsProperties.templateParamJson()
                    .replace("##code##", code)
                    .replace("##min##", min);
        }
        return "{\"code\":\"" + code + "\",\"min\":\"" + defaultIfBlank(min, DEFAULT_MIN_VALUE) + "\"}";
    }

    private BusinessException mapTeaException(TeaException ex, String defaultCode) {
        String code = ex.getCode();
        if ("FREQUENCY_FAIL".equalsIgnoreCase(code) || "BUSINESS_LIMIT_CONTROL".equalsIgnoreCase(code)) {
            return new BusinessException("VERIFICATION_CODE_COOLDOWN", "短信验证码发送过于频繁，请稍后再试");
        }
        if ("MOBILE_NUMBER_ILLEGAL".equalsIgnoreCase(code)) {
            return new BusinessException("INVALID_PHONE", "手机号格式不正确");
        }
        if ("Unsupported.Account".equalsIgnoreCase(code) || "FUNCTION_NOT_OPENED".equalsIgnoreCase(code)) {
            return new BusinessException("SMS_NOT_CONFIGURED", "阿里云号码认证服务未开通或当前账号无权限调用");
        }
        if ("SmsCodeVerifyFail".equalsIgnoreCase(code)) {
            return new BusinessException("VERIFICATION_CODE_INVALID", "短信验证码错误或已失效");
        }
        return new BusinessException(defaultCode, safeMessage(ex.getMessage(), "阿里云号码认证调用失败"));
    }

    private String safeMessage(String message, String fallback) {
        return isBlank(message) ? fallback : message;
    }

    private String defaultIfBlank(String value, String fallback) {
        return isBlank(value) ? fallback : value;
    }

    private int defaultIfNull(Integer value, int fallback) {
        return value == null ? fallback : value;
    }

    private Long asLong(int value) {
        return (long) value;
    }

    private boolean isBlank(String value) {
        return value == null || value.isBlank();
    }
}
