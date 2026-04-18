package com.campusbadminton.booking.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.campusbadminton.booking.common.PageResponse;
import com.campusbadminton.booking.mapper.BookingOrderMapper;
import com.campusbadminton.booking.mapper.CourtMapper;
import com.campusbadminton.booking.model.dto.response.CourtUsageStatResponse;
import com.campusbadminton.booking.model.dto.response.StatsOverviewResponse;
import com.campusbadminton.booking.model.entity.Court;
import com.campusbadminton.booking.model.enums.BookingStatus;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class StatsService {

    private final BookingOrderMapper bookingOrderMapper;
    private final CourtMapper courtMapper;

    public StatsOverviewResponse overview() {
        return new StatsOverviewResponse(
                bookingOrderMapper.countAllBookings(),
                bookingOrderMapper.countByStatus(BookingStatus.PENDING.name()),
                bookingOrderMapper.countByStatus(BookingStatus.APPROVED.name()),
                bookingOrderMapper.countByStatus(BookingStatus.REJECTED.name()),
                bookingOrderMapper.countByStatus(BookingStatus.CANCELLED.name()),
                courtMapper.selectCount(new LambdaQueryWrapper<Court>().eq(Court::getOpenStatus, 1))
        );
    }

    public PageResponse<CourtUsageStatResponse> pageCourtUsageStats(long current, long size) {
        return PageResponse.fromList(current, size, bookingOrderMapper.selectCourtUsageStats());
    }
}
