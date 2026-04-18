package com.campusbadminton.booking.common.exception;

import com.campusbadminton.booking.common.ApiResponse;
import jakarta.validation.ConstraintViolationException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.validation.BindException;
import org.springframework.validation.FieldError;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

@Slf4j
@RestControllerAdvice
public class GlobalExceptionHandler {

    @ExceptionHandler(BusinessException.class)
    public ApiResponse<Void> handleBusiness(BusinessException ex) {
        return ApiResponse.fail(ex.getCode(), ex.getMessage());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ApiResponse<Void> handleMethodArgumentNotValid(MethodArgumentNotValidException ex) {
        FieldError fieldError = ex.getBindingResult().getFieldError();
        String message = fieldError == null ? "请求参数校验失败" : fieldError.getDefaultMessage();
        return ApiResponse.fail("VALIDATION_ERROR", message);
    }

    @ExceptionHandler(BindException.class)
    public ApiResponse<Void> handleBind(BindException ex) {
        FieldError fieldError = ex.getBindingResult().getFieldError();
        String message = fieldError == null ? "参数绑定失败" : fieldError.getDefaultMessage();
        return ApiResponse.fail("VALIDATION_ERROR", message);
    }

    @ExceptionHandler(ConstraintViolationException.class)
    public ApiResponse<Void> handleConstraintViolation(ConstraintViolationException ex) {
        String message = ex.getMessage();
        if (message != null && message.contains(":")) {
            message = message.substring(message.lastIndexOf(':') + 1).trim();
        }
        return ApiResponse.fail("VALIDATION_ERROR", message == null || message.isBlank() ? "请求参数校验失败" : message);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ApiResponse<Void> handleNotReadable(HttpMessageNotReadableException ex) {
        return ApiResponse.fail("BAD_REQUEST", "请求体格式错误");
    }

    @ExceptionHandler({RedisConnectionFailureException.class, DataAccessException.class})
    public ApiResponse<Void> handleDataAccess(Exception ex) {
        log.error("Data access exception", ex);
        return ApiResponse.fail("SERVICE_UNAVAILABLE", "系统服务暂不可用，请稍后重试");
    }

    @ExceptionHandler(Exception.class)
    public ApiResponse<Void> handleOther(Exception ex) {
        log.error("Unhandled exception", ex);
        return ApiResponse.fail("INTERNAL_ERROR", "系统处理失败，请稍后重试");
    }
}
