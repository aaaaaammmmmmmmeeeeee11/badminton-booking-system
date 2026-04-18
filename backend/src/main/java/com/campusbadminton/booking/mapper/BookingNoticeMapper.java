package com.campusbadminton.booking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.campusbadminton.booking.model.entity.BookingNotice;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface BookingNoticeMapper extends BaseMapper<BookingNotice> {
}
