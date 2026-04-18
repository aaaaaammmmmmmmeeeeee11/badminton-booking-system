package com.campusbadminton.booking.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.campusbadminton.booking.common.PageResponse;
import com.campusbadminton.booking.config.AiProperties;
import com.campusbadminton.booking.mapper.BookingOrderMapper;
import com.campusbadminton.booking.mapper.CourtMapper;
import com.campusbadminton.booking.mapper.UserMapper;
import com.campusbadminton.booking.model.dto.response.RecommendationItemResponse;
import com.campusbadminton.booking.model.entity.BookingOrder;
import com.campusbadminton.booking.model.entity.Court;
import com.campusbadminton.booking.model.entity.SysUser;
import com.campusbadminton.booking.model.enums.UserRole;
import com.campusbadminton.booking.security.AuthUser;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

class BookingAiServiceTest {

    @Test
    void shouldReturnFallbackRecommendationsWhenAiDisabled() {
        BookingOrderMapper bookingOrderMapper = mock(BookingOrderMapper.class);
        CourtMapper courtMapper = mock(CourtMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        BookingAiService service = new BookingAiService(
                bookingOrderMapper,
                courtMapper,
                userMapper,
                new AiProperties(false, "http://localhost:8000", Duration.ofSeconds(1), Duration.ofSeconds(1), "CPU"),
                RestClient.builder()
        );

        Court availableCourt = buildCourt(2L, "A02", 1);
        Court conflictCourt = buildCourt(1L, "A01", 1);
        when(courtMapper.selectList(any())).thenReturn(List.of(conflictCourt, availableCourt));
        when(bookingOrderMapper.selectApprovedByDate(any())).thenReturn(List.of(buildApprovedBooking(1L, LocalTime.of(18, 0), LocalTime.of(19, 0))));
        when(bookingOrderMapper.selectByDateRange(any(), any(), isNull())).thenReturn(List.of());
        when(bookingOrderMapper.selectByUserId(1L)).thenReturn(List.of());

        List<RecommendationItemResponse> recommendations = service.getStudentRecommendations(
                new AuthUser(1L, "student01", "测试学生", UserRole.STUDENT),
                LocalDate.now().plusDays(1)
        );

        assertFalse(recommendations.isEmpty());
        assertTrue(recommendations.stream()
                .noneMatch(item -> item.courtId().equals(1L) && item.startTime().equals(LocalTime.of(18, 0))));
    }

    @Test
    void shouldNotWriteRiskSnapshotWhenPagingRiskBookings() {
        BookingOrderMapper bookingOrderMapper = mock(BookingOrderMapper.class);
        CourtMapper courtMapper = mock(CourtMapper.class);
        UserMapper userMapper = mock(UserMapper.class);
        BookingAiService service = new BookingAiService(
                bookingOrderMapper,
                courtMapper,
                userMapper,
                new AiProperties(false, "http://localhost:8000", Duration.ofSeconds(1), Duration.ofSeconds(1), "CPU"),
                RestClient.builder()
        );

        BookingOrder bookingOrder = new BookingOrder();
        bookingOrder.setId(10L);
        bookingOrder.setBookingNo("BK10");
        bookingOrder.setUserId(1L);
        bookingOrder.setCourtId(2L);
        bookingOrder.setBookingDate(LocalDate.now());
        bookingOrder.setStartTime(LocalTime.of(18, 0));
        bookingOrder.setEndTime(LocalTime.of(19, 0));
        bookingOrder.setStatus("APPROVED");
        bookingOrder.setCheckInStatus("NOT_CHECKED_IN");
        bookingOrder.setAiRiskScore(BigDecimal.valueOf(35));
        bookingOrder.setAiRiskTags("行为稳定");
        bookingOrder.setCreatedAt(LocalDateTime.now().minusHours(2));
        bookingOrder.setUpdatedAt(LocalDateTime.now().minusHours(1));

        SysUser user = new SysUser();
        user.setId(1L);
        user.setRealName("测试学生");

        Court court = buildCourt(2L, "A02", 1);
        court.setCourtName("主馆二号场");

        when(bookingOrderMapper.selectByDateRange(any(), any(), isNull())).thenReturn(List.of(bookingOrder));
        when(userMapper.selectBatchIds(any())).thenReturn(List.of(user));
        when(courtMapper.selectBatchIds(any())).thenReturn(List.of(court));

        PageResponse<?> page = service.pageRiskBookings(1, 10);

        assertFalse(page.getRecords().isEmpty());
        verify(bookingOrderMapper, never()).update(isNull(), any());
    }

    private Court buildCourt(Long id, String courtNo, Integer openStatus) {
        Court court = new Court();
        court.setId(id);
        court.setCourtNo(courtNo);
        court.setCourtName(courtNo);
        court.setOpenStatus(openStatus);
        return court;
    }

    private BookingOrder buildApprovedBooking(Long courtId, LocalTime startTime, LocalTime endTime) {
        BookingOrder bookingOrder = new BookingOrder();
        bookingOrder.setId(1L);
        bookingOrder.setCourtId(courtId);
        bookingOrder.setBookingDate(LocalDate.now().plusDays(1));
        bookingOrder.setStartTime(startTime);
        bookingOrder.setEndTime(endTime);
        bookingOrder.setStatus("APPROVED");
        return bookingOrder;
    }
}
