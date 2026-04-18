package com.campusbadminton.booking.service;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.campusbadminton.booking.config.AiProperties;
import com.campusbadminton.booking.mapper.BookingOrderMapper;
import com.campusbadminton.booking.mapper.CourtMapper;
import com.campusbadminton.booking.mapper.UserMapper;
import com.campusbadminton.booking.model.entity.BookingOrder;
import com.campusbadminton.booking.model.entity.Court;
import com.campusbadminton.booking.model.entity.SysUser;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class BookingRiskServiceTest {

    @Test
    void shouldPersistRiskSnapshotWhenEvaluationExists() {
        BookingOrderMapper bookingOrderMapper = mock(BookingOrderMapper.class);
        CourtMapper courtMapper = mock(CourtMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        BookingAiService bookingAiService = new BookingAiService(
                bookingOrderMapper,
                courtMapper,
                userMapper,
                new AiProperties(false, "http://localhost:8000", Duration.ofSeconds(1), Duration.ofSeconds(1), "CPU"),
                RestClient.builder()
        );
        BookingRiskService bookingRiskService = new BookingRiskService(bookingOrderMapper, bookingAiService);

        BookingOrder bookingOrder = new BookingOrder();
        bookingOrder.setId(12L);
        bookingOrder.setBookingNo("BK-12");
        bookingOrder.setUserId(1L);
        bookingOrder.setCourtId(2L);
        bookingOrder.setBookingDate(LocalDate.now());
        bookingOrder.setStartTime(LocalTime.of(18, 0));
        bookingOrder.setEndTime(LocalTime.of(19, 0));
        bookingOrder.setStatus("APPROVED");
        bookingOrder.setCheckInStatus("NOT_CHECKED_IN");
        bookingOrder.setCreatedAt(LocalDateTime.now().minusHours(2));
        bookingOrder.setUpdatedAt(LocalDateTime.now().minusHours(1));

        SysUser user = new SysUser();
        user.setId(1L);
        user.setRealName("测试学生");

        Court court = new Court();
        court.setId(2L);
        court.setCourtName("主馆二号场");

        when(bookingOrderMapper.selectById(12L)).thenReturn(bookingOrder);
        when(bookingOrderMapper.selectByDateRange(any(), any(), isNull())).thenReturn(List.of(bookingOrder));
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(user));
        when(courtMapper.selectBatchIds(any())).thenReturn(List.of(court));

        bookingRiskService.refreshRiskSnapshot(12L);

        verify(bookingOrderMapper, times(1)).update(isNull(), any());
    }
}
