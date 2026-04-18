package com.campusbadminton.booking.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("booking_notice")
public class BookingNotice {

    @TableId(type = IdType.AUTO)
    private Long id;
    private Long userId;
    private Long bookingId;
    private String noticeTitle;
    private String noticeContent;
    private Integer isRead;
    private LocalDateTime createdAt;
}
