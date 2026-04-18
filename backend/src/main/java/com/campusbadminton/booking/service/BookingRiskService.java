package com.campusbadminton.booking.service;

import com.baomidou.mybatisplus.core.conditions.update.UpdateWrapper;
import com.campusbadminton.booking.mapper.BookingOrderMapper;
import com.campusbadminton.booking.model.entity.BookingOrder;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

@Service
@RequiredArgsConstructor
public class BookingRiskService {

    private final BookingOrderMapper bookingOrderMapper;
    private final BookingAiService bookingAiService;

    public void refreshRiskSnapshot(Long bookingId) {
        if (bookingId == null) {
            return;
        }
        BookingOrder bookingOrder = bookingOrderMapper.selectById(bookingId);
        if (bookingOrder == null) {
            return;
        }
        refreshRiskSnapshot(bookingOrder);
    }

    public void refreshRiskSnapshot(BookingOrder bookingOrder) {
        if (bookingOrder == null || bookingOrder.getId() == null) {
            return;
        }
        Map<Long, BookingAiService.RiskEvaluation> evaluations =
                bookingAiService.evaluateRiskBookings(List.of(bookingOrder));
        BookingAiService.RiskEvaluation evaluation = evaluations.get(bookingOrder.getId());
        if (evaluation == null) {
            return;
        }

        bookingOrderMapper.update(
                null,
                new UpdateWrapper<BookingOrder>()
                        .eq("id", bookingOrder.getId())
                        .set("ai_risk_score", BigDecimal.valueOf(evaluation.riskScore()))
                        .set("ai_risk_tags", String.join(",", evaluation.tags()))
        );
    }
}
