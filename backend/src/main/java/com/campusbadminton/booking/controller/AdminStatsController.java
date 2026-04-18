package com.campusbadminton.booking.controller;

import com.campusbadminton.booking.common.ApiResponse;
import com.campusbadminton.booking.common.PageResponse;
import com.campusbadminton.booking.model.dto.response.CourtUsageStatResponse;
import com.campusbadminton.booking.model.dto.response.StatsOverviewResponse;
import com.campusbadminton.booking.service.StatsService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/stats")
@RequiredArgsConstructor
public class AdminStatsController {

    private final StatsService statsService;

    @GetMapping("/overview")
    public ApiResponse<StatsOverviewResponse> overview() {
        return ApiResponse.success(statsService.overview());
    }

    @GetMapping("/courts/usage")
    public ApiResponse<PageResponse<CourtUsageStatResponse>> courtUsageStats(
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "1") long current,
            @org.springframework.web.bind.annotation.RequestParam(defaultValue = "10") long size
    ) {
        return ApiResponse.success(statsService.pageCourtUsageStats(current, size));
    }
}
