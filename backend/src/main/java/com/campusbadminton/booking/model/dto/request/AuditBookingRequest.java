package com.campusbadminton.booking.model.dto.request;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AuditBookingRequest(
        @NotNull(message = "请指定审核结果") Boolean approved,
        @Size(max = 255, message = "审核备注长度不能超过255个字符") String auditRemark
) {
}
