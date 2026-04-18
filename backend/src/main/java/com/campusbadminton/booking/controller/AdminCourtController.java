package com.campusbadminton.booking.controller;

import com.campusbadminton.booking.common.ApiResponse;
import com.campusbadminton.booking.common.PageResponse;
import com.campusbadminton.booking.model.dto.request.SaveCourtRequest;
import com.campusbadminton.booking.model.dto.response.CourtResponse;
import com.campusbadminton.booking.service.CourtService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/courts")
@RequiredArgsConstructor
public class AdminCourtController {

    private final CourtService courtService;

    @GetMapping
    public ApiResponse<PageResponse<CourtResponse>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size,
            @RequestParam(required = false) Integer openStatus
    ) {
        return ApiResponse.success(courtService.pageAdminCourts(current, size, openStatus));
    }

    @PostMapping
    public ApiResponse<CourtResponse> create(@Valid @RequestBody SaveCourtRequest request) {
        return ApiResponse.success("场地新增成功", courtService.saveCourt(request));
    }

    @PutMapping("/{id}")
    public ApiResponse<CourtResponse> update(@PathVariable("id") Long id, @Valid @RequestBody SaveCourtRequest request) {
        SaveCourtRequest actualRequest = new SaveCourtRequest(
                id,
                request.courtNo(),
                request.courtName(),
                request.location(),
                request.openStatus(),
                request.description()
        );
        return ApiResponse.success("场地更新成功", courtService.saveCourt(actualRequest));
    }

    @PutMapping("/{id}/status")
    public ApiResponse<Void> updateStatus(@PathVariable("id") Long id, @RequestParam Integer openStatus) {
        courtService.updateCourtStatus(id, openStatus);
        return ApiResponse.success("场地状态更新成功", null);
    }
}
