package com.campusbadminton.booking.service;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.campusbadminton.booking.mapper.BookingOrderMapper;
import java.time.LocalDate;
import java.time.LocalTime;
import org.junit.jupiter.api.Test;

class BookingConflictValidatorTest {

    @Test
    void shouldReturnTrueWhenApprovedConflictExists() {
        BookingOrderMapper bookingOrderMapper = mock(BookingOrderMapper.class);
        BookingConflictValidator validator = new BookingConflictValidator(bookingOrderMapper);
        when(bookingOrderMapper.countApprovedConflicts(1L, LocalDate.now(), LocalTime.of(18, 0), LocalTime.of(19, 0), null))
                .thenReturn(1L);

        assertTrue(validator.hasApprovedConflict(1L, LocalDate.now(), LocalTime.of(18, 0), LocalTime.of(19, 0), null));
    }

    @Test
    void shouldReturnFalseWhenApprovedConflictDoesNotExist() {
        BookingOrderMapper bookingOrderMapper = mock(BookingOrderMapper.class);
        BookingConflictValidator validator = new BookingConflictValidator(bookingOrderMapper);
        when(bookingOrderMapper.countApprovedConflicts(1L, LocalDate.now(), LocalTime.of(18, 0), LocalTime.of(19, 0), null))
                .thenReturn(0L);

        assertFalse(validator.hasApprovedConflict(1L, LocalDate.now(), LocalTime.of(18, 0), LocalTime.of(19, 0), null));
    }
}
