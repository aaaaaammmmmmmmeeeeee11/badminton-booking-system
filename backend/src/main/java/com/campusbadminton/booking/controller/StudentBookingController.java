package com.campusbadminton.booking.controller;

import com.campusbadminton.booking.common.ApiResponse;
import com.campusbadminton.booking.common.PageResponse;
import com.campusbadminton.booking.model.dto.request.ConfirmCheckInRequest;
import com.campusbadminton.booking.model.dto.request.CreateBookingRequest;
import com.campusbadminton.booking.model.dto.response.BookingSummaryResponse;
import com.campusbadminton.booking.model.dto.response.CheckInTokenResponse;
import com.campusbadminton.booking.security.AuthContext;
import com.campusbadminton.booking.security.AuthUser;
import com.campusbadminton.booking.service.BookingService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/bookings")
@RequiredArgsConstructor
public class StudentBookingController {

    private final BookingService bookingService;

    @PostMapping
    public ApiResponse<BookingSummaryResponse> create(@Valid @RequestBody CreateBookingRequest request) {
        AuthUser authUser = AuthContext.getRequiredUser();
        return ApiResponse.success("预约申请提交成功", bookingService.createBooking(authUser, request));
    }

    @GetMapping
    public ApiResponse<PageResponse<BookingSummaryResponse>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bookingDate
    ) {
        return ApiResponse.success(bookingService.pageMyBookings(AuthContext.getRequiredUser(), current, size, status, bookingDate));
    }

    @GetMapping("/{id}")
    public ApiResponse<BookingSummaryResponse> detail(@PathVariable("id") Long id) {
        return ApiResponse.success(bookingService.getBookingDetail(id, AuthContext.getRequiredUser(), false));
    }

    @PutMapping("/{id}/cancel")
    public ApiResponse<Void> cancel(@PathVariable("id") Long id) {
        bookingService.cancelBooking(AuthContext.getRequiredUser(), id);
        return ApiResponse.success("预约取消成功", null);
    }

    @PostMapping("/{id}/check-in-token")
    public ApiResponse<CheckInTokenResponse> generateCheckInToken(@PathVariable("id") Long id) {
        return ApiResponse.success("签到二维码已生成", bookingService.generateCheckInToken(AuthContext.getRequiredUser(), id));
    }

    @PostMapping("/check-in/confirm")
    public ApiResponse<BookingSummaryResponse> confirmCheckIn(@Valid @RequestBody ConfirmCheckInRequest request) {
        return ApiResponse.success("签到成功", bookingService.confirmCheckInByToken(AuthContext.getRequiredUser(), request.token()));
    }
}
