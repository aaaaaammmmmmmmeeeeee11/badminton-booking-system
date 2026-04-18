package com.campusbadminton.booking.model.dto.request;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record SaveCourtRequest(
        Long id,
        @NotBlank(message = "场地编号不能为空")
        @Size(max = 30, message = "场地编号长度不能超过30个字符")
        String courtNo,
        @NotBlank(message = "场地名称不能为空")
        @Size(max = 50, message = "场地名称长度不能超过50个字符")
        String courtName,
        @Size(max = 100, message = "场地位置长度不能超过100个字符")
        String location,
        @NotNull(message = "请指定场地开放状态")
        @Min(value = 0, message = "场地开放状态只能是0或1")
        @Max(value = 1, message = "场地开放状态只能是0或1")
        Integer openStatus,
        @Size(max = 255, message = "场地备注长度不能超过255个字符")
        String description
) {
}
