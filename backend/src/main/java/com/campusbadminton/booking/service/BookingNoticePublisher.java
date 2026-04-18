package com.campusbadminton.booking.service;

import com.campusbadminton.booking.mapper.BookingNoticeMapper;
import com.campusbadminton.booking.model.entity.BookingNotice;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BookingNoticePublisher {

    private final BookingNoticeMapper bookingNoticeMapper;

    public void publish(Long userId, Long bookingId, String title, String content) {
        BookingNotice notice = new BookingNotice();
        notice.setUserId(userId);
        notice.setBookingId(bookingId);
        notice.setNoticeTitle(title);
        notice.setNoticeContent(content);
        notice.setIsRead(0);
        bookingNoticeMapper.insert(notice);
    }
}
