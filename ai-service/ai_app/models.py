from __future__ import annotations

from datetime import date, time
from typing import List

from pydantic import BaseModel, Field


class RecommendationCandidate(BaseModel):
    courtId: int
    courtNo: str
    courtName: str
    bookingDate: date
    startTime: time
    endTime: time
    weekday: str
    timeBucket: str
    hotness: float
    recentOccupancy: float
    userHabitScore: float
    cancelRate: float
    approvalRate: float
    recentFrequency: float
    conflictDensity: float
    hardConflict: bool


class RecommendationRequest(BaseModel):
    deviceTarget: str = "CPU"
    bookingDate: date
    candidates: List[RecommendationCandidate]


class RecommendationScore(BaseModel):
    slotKey: str
    score: float
    successProbability: float
    conflictRisk: float
    reasons: List[str]


class RecommendationResponse(BaseModel):
    degraded: bool = False
    recommendations: List[RecommendationScore]


class AlternativeSlot(BaseModel):
    courtId: int
    courtNo: str
    courtName: str
    bookingDate: date
    startTime: time
    endTime: time
    score: float


class ReviewAssistCandidate(BaseModel):
    bookingId: int
    bookingNo: str
    userId: int
    userName: str
    courtId: int
    courtName: str
    bookingDate: date
    startTime: time
    endTime: time
    submitLeadScore: float
    noShowRate: float
    cancelRate: float
    fairnessScore: float
    conflictDensity: float
    hasApprovedConflict: bool
    alternativeSlots: List[AlternativeSlot] = Field(default_factory=list)


class ReviewAssistRequest(BaseModel):
    deviceTarget: str = "CPU"
    items: List[ReviewAssistCandidate]


class ReviewAssistScore(BaseModel):
    bookingId: int
    priorityScore: float
    reasons: List[str]


class ReviewAssistResponse(BaseModel):
    degraded: bool = False
    items: List[ReviewAssistScore]


class RiskCandidate(BaseModel):
    bookingId: int
    bookingNo: str
    userId: int
    userName: str
    courtName: str
    bookingDate: date
    startTime: time
    endTime: time
    status: str
    checkInStatus: str
    intenseApplyCount: int
    lateCancel: bool
    sameDayRushCount: int
    cancelRate: float
    noShowRate: float


class RiskRequest(BaseModel):
    deviceTarget: str = "CPU"
    items: List[RiskCandidate]


class RiskScore(BaseModel):
    bookingId: int
    riskScore: float
    tags: List[str]
    suggestion: str


class RiskResponse(BaseModel):
    degraded: bool = False
    items: List[RiskScore]
