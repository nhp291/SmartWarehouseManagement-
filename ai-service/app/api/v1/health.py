from datetime import datetime, timezone
import numpy as np
import pandas as pd
import sklearn
from fastapi import APIRouter

router = APIRouter(tags=["Health"])


@router.get("/health")
def health_check() -> dict:
    return {
        "service": "iscms-ai-service",
        "status": "UP",
        "environment": "python",
        "ml_stack": {
            "numpy": np.__version__,
            "pandas": pd.__version__,
            "scikit_learn": sklearn.__version__,
        },
        "timestamp": datetime.now(timezone.utc).isoformat(),
    }
