from __future__ import annotations

from typing import List

from .models import (
    RecommendationCandidate,
    RecommendationScore,
    ReviewAssistCandidate,
    ReviewAssistScore,
    RiskCandidate,
    RiskScore,
)


def clamp(value: float, min_value: float, max_value: float) -> float:
    return max(min_value, min(max_value, value))


def round2(value: float) -> float:
    return round(value, 2)


def score_recommendations(candidates: List[RecommendationCandidate]) -> List[RecommendationScore]:
    items: List[RecommendationScore] = []
    for candidate in candidates:
        success_probability = (
            0.84
            - candidate.hotness * 0.18
            - candidate.recentOccupancy * 0.15
            - candidate.cancelRate * 0.18
            - candidate.conflictDensity * 0.28
            + candidate.userHabitScore * 0.16
            + candidate.approvalRate * 0.12
            - candidate.recentFrequency * 0.07
        )
        if candidate.hardConflict:
            success_probability -= 0.45
        success_probability = clamp(success_probability, 0.05, 0.98)
        conflict_risk = clamp(candidate.conflictDensity * 0.8 + (0.25 if candidate.hardConflict else 0), 0.02, 0.99)
        score = clamp(success_probability * 100 - conflict_risk * 18, 5, 98)

        reasons: List[str] = []
        if candidate.hardConflict:
            reasons.append("当前时段已存在通过预约，建议优先更换时段")
        else:
            if candidate.userHabitScore >= 0.45:
                reasons.append("与学生历史预约习惯接近，调整成本更低")
            if candidate.conflictDensity <= 0.35:
                reasons.append("该时段近期冲突较少，更容易预约成功")
            if candidate.hotness <= 0.4:
                reasons.append("该场地近期热度适中，审核压力较小")
        if not reasons:
            reasons.append("已综合场地热度、占用率与个人习惯进行推荐")

        items.append(
            RecommendationScore(
                slotKey=f"{candidate.courtId}|{candidate.bookingDate}|{candidate.startTime}|{candidate.endTime}",
                score=round2(score),
                successProbability=round2(success_probability),
                conflictRisk=round2(conflict_risk),
                reasons=reasons,
            )
        )

    items.sort(key=lambda item: item.score, reverse=True)
    return items


def score_review_assist(candidates: List[ReviewAssistCandidate]) -> List[ReviewAssistScore]:
    items: List[ReviewAssistScore] = []
    for candidate in candidates:
        priority_score = (
            0.48 * candidate.submitLeadScore
            + 0.18 * (1 - candidate.noShowRate)
            + 0.14 * (1 - candidate.cancelRate)
            + 0.12 * candidate.fairnessScore
            + 0.08 * (1 - candidate.conflictDensity)
        )
        if candidate.hasApprovedConflict:
            priority_score -= 0.22
        priority_score = clamp(priority_score * 100, 10, 99)

        reasons: List[str] = []
        if candidate.submitLeadScore >= 0.9:
            reasons.append("提交时间更靠前，优先级更高")
        if candidate.noShowRate <= 0.1:
            reasons.append("历史违约率较低，履约更稳定")
        if candidate.cancelRate <= 0.2:
            reasons.append("近期取消率较低，资源利用更可靠")
        if candidate.hasApprovedConflict:
            reasons.append("与已通过预约冲突，建议改期处理")
        if not reasons:
            reasons.append("已按提交时间、违约风险、近期取消率和资源公平性综合评分")

        items.append(ReviewAssistScore(bookingId=candidate.bookingId, priorityScore=round2(priority_score), reasons=reasons))

    items.sort(key=lambda item: item.priorityScore, reverse=True)
    return items


def score_risk(candidates: List[RiskCandidate]) -> List[RiskScore]:
    items: List[RiskScore] = []
    for candidate in candidates:
        risk_score = 12.0
        tags: List[str] = []
        if candidate.intenseApplyCount >= 3:
            risk_score += 26
            tags.append("短时多次申请")
        if candidate.sameDayRushCount >= 3:
            risk_score += 18
            tags.append("同日占用多个时段")
        if candidate.cancelRate >= 0.35:
            risk_score += 22
            tags.append("取消率偏高")
        if candidate.noShowRate >= 0.2:
            risk_score += 26
            tags.append("存在爽约风险")
        if candidate.lateCancel:
            risk_score += 18
            tags.append("临近开场取消")
        if candidate.checkInStatus == "NO_SHOW":
            risk_score += 12
            tags.append("已记录爽约")
        risk_score = clamp(risk_score, 8, 99)
        if not tags:
            tags.append("行为稳定")
        suggestion = (
            "建议管理员重点核查并限制重复占坑行为"
            if risk_score >= 70
            else "建议审核时结合历史履约情况人工复核"
            if risk_score >= 45
            else "当前风险可控，按常规流程处理"
        )
        items.append(RiskScore(bookingId=candidate.bookingId, riskScore=round2(risk_score), tags=tags, suggestion=suggestion))

    items.sort(key=lambda item: item.riskScore, reverse=True)
    return items
