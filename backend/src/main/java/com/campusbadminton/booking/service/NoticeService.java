package com.campusbadminton.booking.service;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbadminton.booking.common.PageResponse;
import com.campusbadminton.booking.common.exception.BusinessException;
import com.campusbadminton.booking.mapper.BookingNoticeMapper;
import com.campusbadminton.booking.model.dto.response.NoticeResponse;
import com.campusbadminton.booking.model.entity.BookingNotice;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class NoticeService {

    private final BookingNoticeMapper bookingNoticeMapper;

    public PageResponse<NoticeResponse> pageMyNotices(Long userId, long current, long size) {
        Page<BookingNotice> page = bookingNoticeMapper.selectPage(
                new Page<>(current, size),
                new LambdaQueryWrapper<BookingNotice>()
                        .eq(BookingNotice::getUserId, userId)
                        .orderByDesc(BookingNotice::getCreatedAt)
        );
        List<NoticeResponse> records = page.getRecords().stream().map(this::toResponse).toList();
        return new PageResponse<>(page.getCurrent(), page.getSize(), page.getTotal(), records);
    }

    public long unreadCount(Long userId) {
        return bookingNoticeMapper.selectCount(new LambdaQueryWrapper<BookingNotice>()
                .eq(BookingNotice::getUserId, userId)
                .eq(BookingNotice::getIsRead, 0));
    }

    @Transactional
    public void markRead(Long noticeId, Long userId) {
        BookingNotice notice = bookingNoticeMapper.selectById(noticeId);
        if (notice == null) {
            throw new BusinessException("NOTICE_NOT_FOUND", "通知不存在");
        }
        if (!notice.getUserId().equals(userId)) {
            throw new BusinessException("FORBIDDEN", "无权操作其他用户通知");
        }
        bookingNoticeMapper.update(
                null,
                new LambdaUpdateWrapper<BookingNotice>()
                        .eq(BookingNotice::getId, noticeId)
                        .set(BookingNotice::getIsRead, 1)
        );
    }

    @Transactional
    public void markAllRead(Long userId) {
        bookingNoticeMapper.update(
                null,
                new LambdaUpdateWrapper<BookingNotice>()
                        .eq(BookingNotice::getUserId, userId)
                        .eq(BookingNotice::getIsRead, 0)
                        .set(BookingNotice::getIsRead, 1)
        );
    }

    private NoticeResponse toResponse(BookingNotice notice) {
        return new NoticeResponse(
                notice.getId(),
                notice.getBookingId(),
                notice.getNoticeTitle(),
                notice.getNoticeContent(),
                notice.getIsRead(),
                notice.getCreatedAt()
        );
    }
}
