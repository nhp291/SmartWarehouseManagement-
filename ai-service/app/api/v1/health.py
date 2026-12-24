from datetime import datetime, timezone
import numpy as np
import pandas as pd
import sklearn
from fastapi import APIRouter

from app.core.config import get_settings

router = APIRouter(tags=["Health"])


@router.get("/health")
def health_check() -> dict:
    settings = get_settings()
    return {
        "service": "iscms-ai-service",
        "status": "UP",
        "environment": settings.ai_service_env,
        "ml_stack": {
            "numpy": np.__version__,
            "pandas": pd.__version__,
            "scikit_learn": sklearn.__version__,
        },
        "timestamp": datetime.now(timezone.utc).isoformat(),
    }
