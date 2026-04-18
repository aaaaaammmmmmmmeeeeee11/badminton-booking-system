package com.campusbadminton.booking.model.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AttendanceUpdateRequest(
        @NotBlank(message = "请选择签到状态") String checkInStatus,
        @Size(max = 255, message = "备注长度不能超过255个字符") String auditRemark
) {
}
