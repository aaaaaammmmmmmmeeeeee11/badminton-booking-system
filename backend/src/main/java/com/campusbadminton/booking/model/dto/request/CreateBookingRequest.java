package com.campusbadminton.booking.model.dto.request;

import com.fasterxml.jackson.annotation.JsonFormat;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalTime;

public record CreateBookingRequest(
        @NotNull(message = "请选择场地") Long courtId,
        @NotNull(message = "请选择预约日期") @JsonFormat(pattern = "yyyy-MM-dd") LocalDate bookingDate,
        @NotNull(message = "请选择开始时间") @JsonFormat(pattern = "HH:mm:ss") LocalTime startTime,
        @NotNull(message = "请选择结束时间") @JsonFormat(pattern = "HH:mm:ss") LocalTime endTime
) {
}
