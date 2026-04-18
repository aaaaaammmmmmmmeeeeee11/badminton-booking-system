package com.campusbadminton.booking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbadminton.booking.model.entity.Court;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface CourtMapper extends BaseMapper<Court> {
}
