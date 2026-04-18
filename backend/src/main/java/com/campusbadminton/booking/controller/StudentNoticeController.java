package com.campusbadminton.booking.controller;

import com.campusbadminton.booking.common.ApiResponse;
import com.campusbadminton.booking.common.PageResponse;
import com.campusbadminton.booking.model.dto.response.NoticeResponse;
import com.campusbadminton.booking.security.AuthContext;
import com.campusbadminton.booking.service.NoticeService;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/student/notices")
@RequiredArgsConstructor
public class StudentNoticeController {

    private final NoticeService noticeService;

    @GetMapping
    public ApiResponse<PageResponse<NoticeResponse>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "10") long size
    ) {
        return ApiResponse.success(noticeService.pageMyNotices(AuthContext.getRequiredUser().id(), current, size));
    }

    @GetMapping("/unread-count")
    public ApiResponse<Long> unreadCount() {
        return ApiResponse.success(noticeService.unreadCount(AuthContext.getRequiredUser().id()));
    }

    @PutMapping("/{id}/read")
    public ApiResponse<Void> markRead(@PathVariable("id") Long id) {
        noticeService.markRead(id, AuthContext.getRequiredUser().id());
        return ApiResponse.success("通知已标记为已读", null);
    }

    @PutMapping("/read-all")
    public ApiResponse<Void> markAllRead() {
        noticeService.markAllRead(AuthContext.getRequiredUser().id());
        return ApiResponse.success("全部通知已标记为已读", null);
    }
}
