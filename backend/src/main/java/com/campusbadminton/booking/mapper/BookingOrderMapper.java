package com.campusbadminton.booking.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.campusbadminton.booking.model.dto.response.BookingSummaryResponse;
import com.campusbadminton.booking.model.dto.response.CourtUsageStatResponse;
import com.campusbadminton.booking.model.entity.BookingOrder;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface BookingOrderMapper extends BaseMapper<BookingOrder> {

    @Select("""
            <script>
            SELECT bo.id,
                   bo.booking_no AS bookingNo,
                   bo.user_id AS userId,
                   u.real_name AS userName,
                   bo.court_id AS courtId,
                   c.court_no AS courtNo,
                   c.court_name AS courtName,
                   bo.booking_date AS bookingDate,
                   bo.start_time AS startTime,
                   bo.end_time AS endTime,
                   bo.status,
                   bo.audit_remark AS auditRemark,
                   bo.check_in_status AS checkInStatus,
                   bo.check_in_time AS checkInTime,
                   bo.ai_risk_score AS aiRiskScore,
                   bo.ai_risk_tags AS aiRiskTags,
                   bo.created_at AS createdAt
            FROM booking_order bo
            INNER JOIN court c ON bo.court_id = c.id
            INNER JOIN sys_user u ON bo.user_id = u.id
            WHERE bo.user_id = #{userId}
            <if test="status != null and status != ''">
                AND bo.status = #{status}
            </if>
            <if test="bookingDate != null">
                AND bo.booking_date = #{bookingDate}
            </if>
            ORDER BY bo.created_at DESC
            </script>
            """)
    List<BookingSummaryResponse> selectStudentBookings(Page<BookingSummaryResponse> page,
                                                       @Param("userId") Long userId,
                                                       @Param("status") String status,
                                                       @Param("bookingDate") LocalDate bookingDate);

    @Select("""
            <script>
            SELECT bo.id,
                   bo.booking_no AS bookingNo,
                   bo.user_id AS userId,
                   u.real_name AS userName,
                   bo.court_id AS courtId,
                   c.court_no AS courtNo,
                   c.court_name AS courtName,
                   bo.booking_date AS bookingDate,
                   bo.start_time AS startTime,
                   bo.end_time AS endTime,
                   bo.status,
                   bo.audit_remark AS auditRemark,
                   bo.check_in_status AS checkInStatus,
                   bo.check_in_time AS checkInTime,
                   bo.ai_risk_score AS aiRiskScore,
                   bo.ai_risk_tags AS aiRiskTags,
                   bo.created_at AS createdAt
            FROM booking_order bo
            INNER JOIN court c ON bo.court_id = c.id
            INNER JOIN sys_user u ON bo.user_id = u.id
            WHERE 1 = 1
            <if test="status != null and status != ''">
                AND bo.status = #{status}
            </if>
            <if test="bookingDate != null">
                AND bo.booking_date = #{bookingDate}
            </if>
            <if test="userName != null and userName != ''">
                AND u.real_name LIKE CONCAT('%', #{userName}, '%')
            </if>
            <if test="courtId != null">
                AND bo.court_id = #{courtId}
            </if>
            ORDER BY
              CASE bo.status
                WHEN 'PENDING' THEN 0
                ELSE 1
              END,
              bo.created_at DESC
            </script>
            """)
    List<BookingSummaryResponse> selectAdminBookings(Page<BookingSummaryResponse> page,
                                                     @Param("status") String status,
                                                     @Param("bookingDate") LocalDate bookingDate,
                                                     @Param("userName") String userName,
                                                     @Param("courtId") Long courtId);

    @Select("""
            SELECT COUNT(1)
            FROM booking_order
            WHERE court_id = #{courtId}
              AND booking_date = #{bookingDate}
              AND status = 'APPROVED'
              AND start_time < #{endTime}
              AND end_time > #{startTime}
              AND (#{excludeId} IS NULL OR id <> #{excludeId})
            """)
    long countApprovedConflicts(@Param("courtId") Long courtId,
                                @Param("bookingDate") LocalDate bookingDate,
                                @Param("startTime") LocalTime startTime,
                                @Param("endTime") LocalTime endTime,
                                @Param("excludeId") Long excludeId);

    @Select("""
            SELECT *
            FROM booking_order
            WHERE booking_date = #{bookingDate}
              AND status = 'APPROVED'
            ORDER BY start_time ASC
            """)
    List<BookingOrder> selectApprovedByDate(@Param("bookingDate") LocalDate bookingDate);

    @Select("""
            SELECT *
            FROM booking_order
            WHERE user_id = #{userId}
            ORDER BY created_at DESC
            """)
    List<BookingOrder> selectByUserId(@Param("userId") Long userId);

    @Select("""
            <script>
            SELECT *
            FROM booking_order
            WHERE booking_date BETWEEN #{startDate} AND #{endDate}
            <if test="userId != null">
                AND user_id = #{userId}
            </if>
            ORDER BY booking_date DESC, start_time DESC
            </script>
            """)
    List<BookingOrder> selectByDateRange(@Param("startDate") LocalDate startDate,
                                         @Param("endDate") LocalDate endDate,
                                         @Param("userId") Long userId);

    @Select("SELECT COUNT(1) FROM booking_order")
    long countAllBookings();

    @Select("SELECT COUNT(1) FROM booking_order WHERE status = #{status}")
    long countByStatus(@Param("status") String status);

    @Select("""
            SELECT c.id AS courtId,
                   c.court_no AS courtNo,
                   c.court_name AS courtName,
                   COUNT(bo.id) AS usageCount
            FROM court c
            LEFT JOIN booking_order bo
              ON bo.court_id = c.id
             AND bo.status = 'APPROVED'
            GROUP BY c.id, c.court_no, c.court_name
            ORDER BY usageCount DESC, c.court_no ASC
            """)
    List<CourtUsageStatResponse> selectCourtUsageStats();
}
