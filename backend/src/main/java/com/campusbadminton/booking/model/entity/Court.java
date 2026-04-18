package com.campusbadminton.booking.model.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import java.time.LocalDateTime;
import lombok.Data;

@Data
@TableName("court")
public class Court {

    @TableId(type = IdType.AUTO)
    private Long id;
    private String courtNo;
    private String courtName;
    private String courtType;
    private String location;
    private Integer openStatus;
    private String description;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
