package com.campusbadminton.booking.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import lombok.Data;

@Data
@TableName("booking_order")
public class BookingOrder {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String bookingNo;
    private Long userId;
    private Long courtId;
    private LocalDate bookingDate;
    private LocalTime startTime;
    private LocalTime endTime;
    private String status;
    private String auditRemark;
    private String checkInStatus;
    private LocalDateTime checkInTime;
    private java.math.BigDecimal aiRiskScore;
    private String aiRiskTags;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
