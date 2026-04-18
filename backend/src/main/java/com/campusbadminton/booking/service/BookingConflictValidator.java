package com.campusbadminton.booking.service;

import com.campusbadminton.booking.mapper.BookingOrderMapper;
import java.time.LocalDate;
import java.time.LocalTime;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BookingConflictValidator {

    private final BookingOrderMapper bookingOrderMapper;

    public boolean hasApprovedConflict(Long courtId, LocalDate bookingDate, LocalTime startTime, LocalTime endTime, Long excludeId) {
        return bookingOrderMapper.countApprovedConflicts(courtId, bookingDate, startTime, endTime, excludeId) > 0;
    }
}
