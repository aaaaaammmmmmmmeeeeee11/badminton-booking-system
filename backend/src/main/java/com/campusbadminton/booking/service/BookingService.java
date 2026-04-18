package com.campusbadminton.booking.service;

import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbadminton.booking.common.PageResponse;
import com.campusbadminton.booking.common.exception.BusinessException;
import com.campusbadminton.booking.mapper.BookingOrderMapper;
import com.campusbadminton.booking.mapper.CourtMapper;
import com.campusbadminton.booking.mapper.UserMapper;
import com.campusbadminton.booking.model.dto.request.AttendanceUpdateRequest;
import com.campusbadminton.booking.model.dto.request.AuditBookingRequest;
import com.campusbadminton.booking.model.dto.request.CreateBookingRequest;
import com.campusbadminton.booking.model.dto.response.BookingSummaryResponse;
import com.campusbadminton.booking.model.dto.response.CheckInTokenResponse;
import com.campusbadminton.booking.model.entity.BookingOrder;
import com.campusbadminton.booking.model.entity.Court;
import com.campusbadminton.booking.model.entity.SysUser;
import com.campusbadminton.booking.model.enums.BookingStatus;
import com.campusbadminton.booking.model.enums.CheckInStatus;
import com.campusbadminton.booking.security.AuthUser;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.concurrent.ThreadLocalRandom;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class BookingService {

    private static final DateTimeFormatter SLOT_FORMATTER = DateTimeFormatter.ofPattern("HH:mm");

    private final BookingOrderMapper bookingOrderMapper;
    private final CourtMapper courtMapper;
    private final UserMapper userMapper;
    private final CheckInTokenService checkInTokenService;
    private final BookingNoticePublisher bookingNoticePublisher;
    private final BookingConflictValidator bookingConflictValidator;
    private final BookingRiskService bookingRiskService;

    @Transactional
    public BookingSummaryResponse createBooking(AuthUser authUser, CreateBookingRequest request) {
        validateBookingTime(request.bookingDate(), request.startTime(), request.endTime());

        Court court = requireCourt(request.courtId());
        if (court.getOpenStatus() == null || court.getOpenStatus() == 0) {
            throw new BusinessException("COURT_CLOSED", court.getCourtName() + " 当前未开放预约，请选择其他场地");
        }
        ensureNoApprovedConflict(
                request.courtId(),
                request.bookingDate(),
                request.startTime(),
                request.endTime(),
                null,
                formatCourtSlot(court.getCourtName(), request.bookingDate(), request.startTime(), request.endTime())
                        + " 已被占用，请更换场地或时段后重试"
        );

        BookingOrder bookingOrder = new BookingOrder();
        bookingOrder.setBookingNo(generateBookingNo());
        bookingOrder.setUserId(authUser.id());
        bookingOrder.setCourtId(request.courtId());
        bookingOrder.setBookingDate(request.bookingDate());
        bookingOrder.setStartTime(request.startTime());
        bookingOrder.setEndTime(request.endTime());
        bookingOrder.setStatus(BookingStatus.PENDING.name());
        bookingOrder.setCheckInStatus(CheckInStatus.NOT_CHECKED_IN.name());
        bookingOrder.setAiRiskScore(BigDecimal.ZERO);
        bookingOrder.setAiRiskTags("");
        bookingOrderMapper.insert(bookingOrder);

        bookingRiskService.refreshRiskSnapshot(bookingOrder);
        bookingNoticePublisher.publish(
                authUser.id(),
                bookingOrder.getId(),
                "预约申请已提交",
                "您已提交 " + formatSlot(bookingOrder) + " 的预约申请，请等待管理员审核"
        );
        return getBookingDetail(bookingOrder.getId(), authUser, false);
    }

    public PageResponse<BookingSummaryResponse> pageMyBookings(AuthUser authUser, long current, long size, String status, LocalDate bookingDate) {
        Page<BookingSummaryResponse> page = new Page<>(current, size);
        List<BookingSummaryResponse> records = bookingOrderMapper.selectStudentBookings(page, authUser.id(), status, bookingDate);
        page.setRecords(records);
        return PageResponse.from(page);
    }

    public PageResponse<BookingSummaryResponse> pageAdminBookings(
            long current,
            long size,
            String status,
            LocalDate bookingDate,
            String userName,
            Long courtId
    ) {
        Page<BookingSummaryResponse> page = new Page<>(current, size);
        List<BookingSummaryResponse> records = bookingOrderMapper.selectAdminBookings(page, status, bookingDate, userName, courtId);
        page.setRecords(records);
        return PageResponse.from(page);
    }

    public BookingSummaryResponse getBookingDetail(Long bookingId, AuthUser authUser, boolean adminView) {
        BookingOrder bookingOrder = requireBooking(bookingId);
        if (!adminView && !bookingOrder.getUserId().equals(authUser.id())) {
            throw new BusinessException("FORBIDDEN", "无权查看其他用户的预约记录");
        }
        return buildBookingDetail(bookingOrder);
    }

    @Transactional
    public void cancelBooking(AuthUser authUser, Long bookingId) {
        BookingOrder bookingOrder = requireOwnedBooking(authUser, bookingId);
        if (CheckInStatus.CHECKED_IN.name().equals(bookingOrder.getCheckInStatus())) {
            throw new BusinessException("BOOKING_STATUS_ERROR", "已签到预约不能取消");
        }
        if (BookingStatus.REJECTED.name().equals(bookingOrder.getStatus()) || BookingStatus.CANCELLED.name().equals(bookingOrder.getStatus())) {
            throw new BusinessException(
                    "BOOKING_STATUS_ERROR",
                    "当前预约状态为 " + getStatusLabel(bookingOrder.getStatus()) + "，不能重复取消"
            );
        }

        bookingOrder.setStatus(BookingStatus.CANCELLED.name());
        bookingOrder.setAuditRemark("用户主动取消预约");
        bookingOrderMapper.update(
                null,
                new LambdaUpdateWrapper<BookingOrder>()
                        .eq(BookingOrder::getId, bookingId)
                        .set(BookingOrder::getStatus, bookingOrder.getStatus())
                        .set(BookingOrder::getAuditRemark, bookingOrder.getAuditRemark())
        );
        checkInTokenService.invalidate(bookingId);
        bookingRiskService.refreshRiskSnapshot(bookingOrder);
        bookingNoticePublisher.publish(authUser.id(), bookingId, "预约已取消", "您已取消 " + formatSlot(bookingOrder) + " 的预约记录");
    }

    @Transactional
    public void auditBooking(Long bookingId, AuditBookingRequest request) {
        BookingOrder bookingOrder = requireBooking(bookingId);
        if (!BookingStatus.PENDING.name().equals(bookingOrder.getStatus())) {
            throw new BusinessException(
                    "BOOKING_STATUS_ERROR",
                    "当前预约状态为 " + getStatusLabel(bookingOrder.getStatus()) + "，不能重复审核"
            );
        }

        String auditRemark = request.auditRemark();
        Court court = courtMapper.selectById(bookingOrder.getCourtId());
        String courtName = court == null ? "该场地" : court.getCourtName();
        if (Boolean.TRUE.equals(request.approved())) {
            ensureNoApprovedConflict(
                    bookingOrder.getCourtId(),
                    bookingOrder.getBookingDate(),
                    bookingOrder.getStartTime(),
                    bookingOrder.getEndTime(),
                    bookingOrder.getId(),
                    "审核失败，"
                            + formatCourtSlot(courtName, bookingOrder.getBookingDate(), bookingOrder.getStartTime(), bookingOrder.getEndTime())
                            + " 已存在其他已通过预约，请刷新列表后重试"
            );
            bookingOrder.setStatus(BookingStatus.APPROVED.name());
            if (auditRemark == null || auditRemark.isBlank()) {
                auditRemark = "预约审核通过";
            }
            bookingNoticePublisher.publish(
                    bookingOrder.getUserId(),
                    bookingId,
                    "预约审核通过",
                    "您的预约已通过审核，" + formatSlot(bookingOrder)
            );
        } else {
            bookingOrder.setStatus(BookingStatus.REJECTED.name());
            if (auditRemark == null || auditRemark.isBlank()) {
                auditRemark = "管理员审核未通过";
            }
            checkInTokenService.invalidate(bookingId);
            bookingNoticePublisher.publish(
                    bookingOrder.getUserId(),
                    bookingId,
                    "预约审核未通过",
                    "您的预约未通过审核，原因：" + auditRemark
            );
        }
        bookingOrder.setAuditRemark(auditRemark);
        bookingOrderMapper.updateById(bookingOrder);
        bookingRiskService.refreshRiskSnapshot(bookingOrder);
    }

    @Transactional
    public CheckInTokenResponse generateCheckInToken(AuthUser authUser, Long bookingId) {
        BookingOrder bookingOrder = requireOwnedBooking(authUser, bookingId);
        if (!BookingStatus.APPROVED.name().equals(bookingOrder.getStatus())) {
            throw new BusinessException("BOOKING_STATUS_ERROR", "仅已通过审核的预约支持生成签到码");
        }
        if (CheckInStatus.CHECKED_IN.name().equals(bookingOrder.getCheckInStatus())) {
            throw new BusinessException("ALREADY_CHECKED_IN", "该预约已完成签到，无需重复生成签到码");
        }

        CheckInTokenService.GeneratedCheckInToken generated = checkInTokenService.generateToken(bookingOrder);
        return new CheckInTokenResponse(
                bookingOrder.getId(),
                bookingOrder.getBookingNo(),
                generated.token(),
                generated.expiresInSeconds(),
                generated.allowedStartAt(),
                generated.allowedEndAt()
        );
    }

    @Transactional
    public BookingSummaryResponse confirmCheckInByToken(AuthUser authUser, String token) {
        CheckInTokenService.CheckInTokenPayload payload = checkInTokenService.validateAndConsume(token, authUser);
        BookingOrder bookingOrder = requireBooking(payload.bookingId());
        if (!bookingOrder.getUserId().equals(authUser.id())) {
            throw new BusinessException("FORBIDDEN", "该签到二维码不属于当前用户");
        }
        if (!BookingStatus.APPROVED.name().equals(bookingOrder.getStatus())) {
            throw new BusinessException("BOOKING_STATUS_ERROR", "仅已通过审核的预约支持签到");
        }
        if (CheckInStatus.CHECKED_IN.name().equals(bookingOrder.getCheckInStatus())) {
            throw new BusinessException("ALREADY_CHECKED_IN", "该预约已完成签到");
        }

        ensureCheckInWindowUnchanged(payload, bookingOrder);
        bookingOrder.setCheckInStatus(CheckInStatus.CHECKED_IN.name());
        bookingOrder.setCheckInTime(LocalDateTime.now());
        bookingOrder.setAuditRemark(appendAuditRemark(bookingOrder.getAuditRemark(), "学生扫码签到成功"));
        bookingOrderMapper.updateById(bookingOrder);
        bookingRiskService.refreshRiskSnapshot(bookingOrder);
        bookingNoticePublisher.publish(
                authUser.id(),
                bookingOrder.getId(),
                "预约签到成功",
                "您已完成 " + formatSlot(bookingOrder) + " 的签到"
        );
        return buildBookingDetail(bookingOrder);
    }

    @Transactional
    public BookingSummaryResponse updateAttendance(Long bookingId, AttendanceUpdateRequest request) {
        BookingOrder bookingOrder = requireBooking(bookingId);
        CheckInStatus checkInStatus = parseCheckInStatus(request.checkInStatus());
        LocalDateTime nextCheckInTime = checkInStatus == CheckInStatus.NOT_CHECKED_IN ? null : LocalDateTime.now();
        bookingOrder.setCheckInStatus(checkInStatus.name());
        bookingOrder.setCheckInTime(nextCheckInTime);
        if (request.auditRemark() != null && !request.auditRemark().isBlank()) {
            bookingOrder.setAuditRemark(appendAuditRemark(bookingOrder.getAuditRemark(), request.auditRemark()));
        }
        bookingOrderMapper.update(
                null,
                new LambdaUpdateWrapper<BookingOrder>()
                        .eq(BookingOrder::getId, bookingId)
                        .set(BookingOrder::getCheckInStatus, checkInStatus.name())
                        .set(BookingOrder::getCheckInTime, nextCheckInTime)
                        .set(BookingOrder::getAuditRemark, bookingOrder.getAuditRemark())
        );

        if (checkInStatus != CheckInStatus.CHECKED_IN) {
            checkInTokenService.invalidate(bookingId);
        }

        bookingRiskService.refreshRiskSnapshot(bookingOrder);
        String title = switch (checkInStatus) {
            case CHECKED_IN -> "出勤状态已更新";
            case NO_SHOW -> "预约已标记爽约";
            case NOT_CHECKED_IN -> "签到状态已重置";
        };
        String content = switch (checkInStatus) {
            case CHECKED_IN -> "管理员已确认您在 " + formatSlot(bookingOrder) + " 完成签到";
            case NO_SHOW -> "管理员已将 " + formatSlot(bookingOrder) + " 标记为爽约";
            case NOT_CHECKED_IN -> "管理员已将 " + formatSlot(bookingOrder) + " 的签到状态重置为未签到";
        };
        bookingNoticePublisher.publish(bookingOrder.getUserId(), bookingId, title, content);
        return buildBookingDetail(bookingOrder);
    }

    private void validateBookingTime(LocalDate bookingDate, LocalTime startTime, LocalTime endTime) {
        if (bookingDate.isBefore(LocalDate.now())) {
            throw new BusinessException("INVALID_BOOKING_DATE", "预约日期不能早于今天，请重新选择");
        }
        if (!endTime.isAfter(startTime)) {
            throw new BusinessException("INVALID_TIME_RANGE", "结束时间必须晚于开始时间，请重新选择预约时段");
        }
    }

    private void ensureCheckInWindowUnchanged(CheckInTokenService.CheckInTokenPayload payload, BookingOrder bookingOrder) {
        LocalDateTime currentWindowStart = LocalDateTime.of(bookingOrder.getBookingDate(), bookingOrder.getStartTime().minusMinutes(30));
        LocalDateTime currentWindowEnd = LocalDateTime.of(bookingOrder.getBookingDate(), bookingOrder.getEndTime().plusMinutes(30));
        if (!currentWindowStart.equals(payload.allowedStartAt()) || !currentWindowEnd.equals(payload.allowedEndAt())) {
            throw new BusinessException("CHECK_IN_TOKEN_INVALID", "预约时间已变更，请重新生成签到码");
        }
    }

    private void ensureNoApprovedConflict(
            Long courtId,
            LocalDate bookingDate,
            LocalTime startTime,
            LocalTime endTime,
            Long excludeId,
            String message
    ) {
        if (bookingConflictValidator.hasApprovedConflict(courtId, bookingDate, startTime, endTime, excludeId)) {
            throw new BusinessException("BOOKING_CONFLICT", message);
        }
    }

    private Court requireCourt(Long courtId) {
        Court court = courtMapper.selectById(courtId);
        if (court == null) {
            throw new BusinessException("COURT_NOT_FOUND", "预约场地不存在");
        }
        return court;
    }

    private BookingOrder requireBooking(Long bookingId) {
        BookingOrder bookingOrder = bookingOrderMapper.selectById(bookingId);
        if (bookingOrder == null) {
            throw new BusinessException("BOOKING_NOT_FOUND", "预约记录不存在");
        }
        return bookingOrder;
    }

    private BookingOrder requireOwnedBooking(AuthUser authUser, Long bookingId) {
        BookingOrder bookingOrder = requireBooking(bookingId);
        if (!bookingOrder.getUserId().equals(authUser.id())) {
            throw new BusinessException("FORBIDDEN", "无权操作其他用户的预约");
        }
        return bookingOrder;
    }

    private CheckInStatus parseCheckInStatus(String rawStatus) {
        try {
            return CheckInStatus.valueOf(rawStatus);
        } catch (IllegalArgumentException ex) {
            throw new BusinessException("INVALID_CHECK_IN_STATUS", "无效的签到状态：" + rawStatus);
        }
    }

    private String generateBookingNo() {
        return "BK" + LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMddHHmmss"))
                + ThreadLocalRandom.current().nextInt(100, 1000);
    }

    private BookingSummaryResponse buildBookingDetail(BookingOrder bookingOrder) {
        SysUser user = userMapper.selectById(bookingOrder.getUserId());
        Court court = courtMapper.selectById(bookingOrder.getCourtId());
        return new BookingSummaryResponse(
                bookingOrder.getId(),
                bookingOrder.getBookingNo(),
                bookingOrder.getUserId(),
                user == null ? null : user.getRealName(),
                bookingOrder.getCourtId(),
                court == null ? null : court.getCourtNo(),
                court == null ? null : court.getCourtName(),
                bookingOrder.getBookingDate(),
                bookingOrder.getStartTime(),
                bookingOrder.getEndTime(),
                bookingOrder.getStatus(),
                bookingOrder.getAuditRemark(),
                bookingOrder.getCheckInStatus(),
                bookingOrder.getCheckInTime(),
                bookingOrder.getAiRiskScore() == null ? 0D : bookingOrder.getAiRiskScore().doubleValue(),
                bookingOrder.getAiRiskTags(),
                bookingOrder.getCreatedAt()
        );
    }

    private String formatSlot(BookingOrder bookingOrder) {
        return bookingOrder.getBookingDate() + " "
                + bookingOrder.getStartTime().format(SLOT_FORMATTER)
                + "-" + bookingOrder.getEndTime().format(SLOT_FORMATTER);
    }

    private String formatCourtSlot(String courtName, LocalDate bookingDate, LocalTime startTime, LocalTime endTime) {
        return courtName + " " + bookingDate + " "
                + startTime.format(SLOT_FORMATTER) + "-" + endTime.format(SLOT_FORMATTER);
    }

    private String getStatusLabel(String status) {
        return switch (status) {
            case "PENDING" -> "待审核";
            case "APPROVED" -> "已通过";
            case "REJECTED" -> "已拒绝";
            case "CANCELLED" -> "已取消";
            default -> status;
        };
    }

    private String appendAuditRemark(String currentRemark, String extraRemark) {
        if (currentRemark == null || currentRemark.isBlank()) {
            return extraRemark;
        }
        return currentRemark + "；" + extraRemark;
    }
}
