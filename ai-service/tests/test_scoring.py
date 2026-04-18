from __future__ import annotations

import unittest
from datetime import date, time

from ai_app.models import RecommendationCandidate, ReviewAssistCandidate, RiskCandidate
from ai_app.scoring import score_recommendations, score_review_assist, score_risk


class ScoringTestCase(unittest.TestCase):

    def test_recommendations_rank_by_score_desc(self) -> None:
        items = score_recommendations([
            RecommendationCandidate(
                courtId=1,
                courtNo="A01",
                courtName="A01",
                bookingDate=date.today(),
                startTime=time(18, 0),
                endTime=time(19, 0),
                weekday="MONDAY",
                timeBucket="18:00",
                hotness=0.1,
                recentOccupancy=0.1,
                userHabitScore=0.6,
                cancelRate=0.05,
                approvalRate=0.8,
                recentFrequency=0.1,
                conflictDensity=0.1,
                hardConflict=False,
            ),
            RecommendationCandidate(
                courtId=2,
                courtNo="A02",
                courtName="A02",
                bookingDate=date.today(),
                startTime=time(20, 0),
                endTime=time(21, 0),
                weekday="MONDAY",
                timeBucket="20:00",
                hotness=0.6,
                recentOccupancy=0.6,
                userHabitScore=0.2,
                cancelRate=0.2,
                approvalRate=0.5,
                recentFrequency=0.3,
                conflictDensity=0.5,
                hardConflict=False,
            ),
        ])
        self.assertGreaterEqual(items[0].score, items[1].score)

    def test_review_assist_includes_conflict_reason(self) -> None:
        items = score_review_assist([
            ReviewAssistCandidate(
                bookingId=1,
                bookingNo="BK1",
                userId=1,
                userName="学生",
                courtId=1,
                courtName="A01",
                bookingDate=date.today(),
                startTime=time(18, 0),
                endTime=time(19, 0),
                submitLeadScore=1,
                noShowRate=0,
                cancelRate=0,
                fairnessScore=0.8,
                conflictDensity=0.7,
                hasApprovedConflict=True,
                alternativeSlots=[],
            )
        ])
        self.assertTrue(any("冲突" in reason for reason in items[0].reasons))

    def test_risk_prefers_high_risk_records(self) -> None:
        items = score_risk([
            RiskCandidate(
                bookingId=1,
                bookingNo="BK1",
                userId=1,
                userName="学生",
                courtName="A01",
                bookingDate=date.today(),
                startTime=time(18, 0),
                endTime=time(19, 0),
                status="APPROVED",
                checkInStatus="NO_SHOW",
                intenseApplyCount=4,
                lateCancel=False,
                sameDayRushCount=3,
                cancelRate=0.4,
                noShowRate=0.3,
            ),
            RiskCandidate(
                bookingId=2,
                bookingNo="BK2",
                userId=1,
                userName="学生",
                courtName="A01",
                bookingDate=date.today(),
                startTime=time(18, 0),
                endTime=time(19, 0),
                status="APPROVED",
                checkInStatus="NOT_CHECKED_IN",
                intenseApplyCount=0,
                lateCancel=False,
                sameDayRushCount=0,
                cancelRate=0.0,
                noShowRate=0.0,
            ),
        ])
        self.assertGreater(items[0].riskScore, items[1].riskScore)


if __name__ == "__main__":
    unittest.main()
