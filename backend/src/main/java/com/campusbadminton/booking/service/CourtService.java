package com.campusbadminton.booking.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.campusbadminton.booking.common.PageResponse;
import com.campusbadminton.booking.common.exception.BusinessException;
import com.campusbadminton.booking.mapper.BookingOrderMapper;
import com.campusbadminton.booking.mapper.CourtMapper;
import com.campusbadminton.booking.model.dto.request.SaveCourtRequest;
import com.campusbadminton.booking.model.dto.response.CourtResponse;
import com.campusbadminton.booking.model.entity.BookingOrder;
import com.campusbadminton.booking.model.entity.Court;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CourtService {

    private final CourtMapper courtMapper;
    private final BookingOrderMapper bookingOrderMapper;

    public PageResponse<CourtResponse> pageStudentCourts(long current, long size, LocalDate bookingDate, Integer openStatus) {
        LocalDate targetDate = bookingDate == null ? LocalDate.now() : bookingDate;
        List<Court> courts = queryCourts(openStatus);
        List<BookingOrder> approvedBookings = bookingOrderMapper.selectApprovedByDate(targetDate);
        Map<Long, List<String>> occupiedMap = approvedBookings.stream()
                .collect(Collectors.groupingBy(
                        BookingOrder::getCourtId,
                        Collectors.mapping(booking -> booking.getStartTime() + " - " + booking.getEndTime(), Collectors.toList())
                ));
        List<CourtResponse> records = courts.stream()
                .map(court -> toResponse(court, occupiedMap.getOrDefault(court.getId(), new ArrayList<>())))
                .toList();
        return PageResponse.fromList(current, size, records);
    }

    public PageResponse<CourtResponse> pageAdminCourts(long current, long size, Integer openStatus) {
        List<CourtResponse> records = queryCourts(openStatus).stream().map(court -> toResponse(court, List.of())).toList();
        return PageResponse.fromList(current, size, records);
    }

    @Transactional
    public CourtResponse saveCourt(SaveCourtRequest request) {
        Court duplicated = courtMapper.selectOne(new LambdaQueryWrapper<Court>()
                .eq(Court::getCourtNo, request.courtNo())
                .ne(request.id() != null, Court::getId, request.id())
                .last("LIMIT 1"));
        if (duplicated != null) {
            throw new BusinessException("COURT_NO_EXISTS", "场地编号已存在");
        }

        Court court = request.id() == null ? new Court() : courtMapper.selectById(request.id());
        if (request.id() != null && court == null) {
            throw new BusinessException("COURT_NOT_FOUND", "场地不存在");
        }

        court.setCourtNo(request.courtNo());
        court.setCourtName(request.courtName());
        court.setCourtType("BADMINTON");
        court.setLocation(request.location());
        court.setOpenStatus(request.openStatus());
        court.setDescription(request.description());

        if (request.id() == null) {
            courtMapper.insert(court);
        } else {
            courtMapper.updateById(court);
        }
        return toResponse(court, List.of());
    }

    @Transactional
    public void updateCourtStatus(Long courtId, Integer openStatus) {
        Court court = courtMapper.selectById(courtId);
        if (court == null) {
            throw new BusinessException("COURT_NOT_FOUND", "场地不存在");
        }
        courtMapper.update(null, new LambdaUpdateWrapper<Court>()
                .eq(Court::getId, courtId)
                .set(Court::getOpenStatus, openStatus));
    }

    private List<Court> queryCourts(Integer openStatus) {
        return courtMapper.selectList(new LambdaQueryWrapper<Court>()
                .eq(openStatus != null, Court::getOpenStatus, openStatus)
                .orderByAsc(Court::getCourtNo));
    }

    private CourtResponse toResponse(Court court, List<String> occupiedSlots) {
        List<String> sortedSlots = occupiedSlots.stream().sorted(Comparator.naturalOrder()).toList();
        return new CourtResponse(
                court.getId(),
                court.getCourtNo(),
                court.getCourtName(),
                court.getCourtType(),
                court.getLocation(),
                court.getOpenStatus(),
                court.getDescription(),
                sortedSlots
        );
    }
}
