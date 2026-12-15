from datetime import datetime, timezone

from app.ml.anomaly_detection.detectors import (
    detect_demand_anomalies,
    detect_movement_outliers,
    detect_slow_moving_anomalies,
    detect_stock_rule_anomalies,
)
from app.schemas.anomaly import AnomalyRequest, AnomalyResponse


def detect_anomalies(req: AnomalyRequest) -> AnomalyResponse:
    detected_at = datetime.now(timezone.utc).isoformat()
    findings = [
        *detect_stock_rule_anomalies(req, detected_at),
        *detect_movement_outliers(req, detected_at),
        *detect_slow_moving_anomalies(req, detected_at),
        *detect_demand_anomalies(req, detected_at),
    ]
    sev_rank = {"CRITICAL": 0, "HIGH": 1, "MEDIUM": 2, "LOW": 3}
    findings.sort(key=lambda f: (sev_rank.get(f.severity, 9), f.anomaly_type))
    return AnomalyResponse(anomalies=findings, detected_at=detected_at)
