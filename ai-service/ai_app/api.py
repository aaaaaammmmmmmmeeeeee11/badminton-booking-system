from __future__ import annotations

from fastapi import FastAPI

from .models import RecommendationRequest, RecommendationResponse, ReviewAssistRequest, ReviewAssistResponse, RiskRequest, RiskResponse
from .scoring import score_recommendations, score_review_assist, score_risk
from .settings import DEVICE_TARGET, MODEL_VERSION


app = FastAPI(title="Campus Badminton AI Service", version="0.1.0")


@app.get("/health")
def health() -> dict:
    return {
        "status": "ok",
        "deviceTarget": DEVICE_TARGET,
        "runtimeMode": "cpu-fallback" if DEVICE_TARGET != "ASCEND" else "ascend-compatible",
    }


@app.get("/model/info")
def model_info() -> dict:
    return {
        "modelVersion": MODEL_VERSION,
        "deviceTarget": DEVICE_TARGET,
        "runtimeBackend": "heuristic",
        "ascendCompatible": True,
    }


@app.post("/predict/recommendations", response_model=RecommendationResponse)
def predict_recommendations(payload: RecommendationRequest) -> RecommendationResponse:
    return RecommendationResponse(recommendations=score_recommendations(payload.candidates))


@app.post("/predict/review-assist", response_model=ReviewAssistResponse)
def predict_review_assist(payload: ReviewAssistRequest) -> ReviewAssistResponse:
    return ReviewAssistResponse(items=score_review_assist(payload.items))


@app.post("/predict/anomaly-risk", response_model=RiskResponse)
def predict_anomaly_risk(payload: RiskRequest) -> RiskResponse:
    return RiskResponse(items=score_risk(payload.items))
