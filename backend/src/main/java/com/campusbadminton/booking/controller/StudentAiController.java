package com.campusbadminton.booking.controller;

import com.campusbadminton.booking.common.ApiResponse;
import com.campusbadminton.booking.model.dto.response.RecommendationItemResponse;
import com.campusbadminton.booking.security.AuthContext;
import com.campusbadminton.booking.service.BookingAiService;
import java.time.LocalDate;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/recommendations")
@RequiredArgsConstructor
public class StudentAiController {

    private final BookingAiService bookingAiService;

    @GetMapping
    public ApiResponse<List<RecommendationItemResponse>> recommendations(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate bookingDate
    ) {
        return ApiResponse.success(bookingAiService.getStudentRecommendations(AuthContext.getRequiredUser(), bookingDate));
    }
}
