package com.campusbadminton.booking.controller;

import com.campusbadminton.booking.common.ApiResponse;
import com.campusbadminton.booking.common.PageResponse;
import com.campusbadminton.booking.model.dto.response.CourtResponse;
import com.campusbadminton.booking.service.CourtService;
import java.time.LocalDate;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/courts")
@RequiredArgsConstructor
public class StudentCourtController {

    private final CourtService courtService;

    @GetMapping
    public ApiResponse<PageResponse<CourtResponse>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bookingDate,
            @RequestParam(required = false) Integer openStatus) {
        return ApiResponse.success(courtService.pageStudentCourts(current, size, bookingDate, openStatus));
    }
}
