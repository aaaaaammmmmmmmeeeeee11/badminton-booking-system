package com.campusbadminton.booking.controller;

import com.campusbadminton.booking.common.ApiResponse;
import com.campusbadminton.booking.common.PageResponse;
import com.campusbadminton.booking.model.dto.request.AttendanceUpdateRequest;
import com.campusbadminton.booking.model.dto.request.AuditBookingRequest;
import com.campusbadminton.booking.model.dto.response.BookingSummaryResponse;
import com.campusbadminton.booking.model.dto.response.ReviewAssistItemResponse;
import com.campusbadminton.booking.model.dto.response.RiskBookingItemResponse;
import com.campusbadminton.booking.security.AuthContext;
import com.campusbadminton.booking.service.BookingAiService;
import com.campusbadminton.booking.service.BookingService;
import jakarta.validation.Valid;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/bookings")
@RequiredArgsConstructor
public class AdminBookingController {

    private final BookingService bookingService;
    private final BookingAiService bookingAiService;

    @GetMapping
    public ApiResponse<PageResponse<BookingSummaryResponse>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bookingDate,
            @RequestParam(required = false) String userName,
            @RequestParam(required = false) Long courtId
    ) {
        return ApiResponse.success(bookingService.pageAdminBookings(current, size, status, bookingDate, userName, courtId));
    }

    @GetMapping("/{id}")
    public ApiResponse<BookingSummaryResponse> detail(@PathVariable("id") Long id) {
        return ApiResponse.success(bookingService.getBookingDetail(id, AuthContext.getRequiredUser(), true));
    }

    @PutMapping("/{id}/audit")
    public ApiResponse<Void> audit(@PathVariable("id") Long id, @Valid @RequestBody AuditBookingRequest request) {
        bookingService.auditBooking(id, request);
        return ApiResponse.success("审核完成", null);
    }

    @GetMapping("/review-assist")
    public ApiResponse<PageResponse<ReviewAssistItemResponse>> reviewAssist(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bookingDate
    ) {
        return ApiResponse.success(bookingAiService.pageReviewAssist(current, size, bookingDate));
    }

    @GetMapping("/risk-bookings")
    public ApiResponse<PageResponse<RiskBookingItemResponse>> riskBookings(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size
    ) {
        return ApiResponse.success(bookingAiService.pageRiskBookings(current, size));
    }

    @PutMapping("/{id}/attendance")
    public ApiResponse<BookingSummaryResponse> updateAttendance(
            @PathVariable("id") Long id,
            @Valid @RequestBody AttendanceUpdateRequest request
    ) {
        return ApiResponse.success("出勤状态已更新", bookingService.updateAttendance(id, request));
    }
}
