import math
from typing import Iterable


def safe_float(value: float, default: float = 0.0) -> float:
    if value is None or math.isnan(value) or math.isinf(value):
        return default
    return float(value)


def validate_non_negative(value: float, field_name: str) -> float:
    cleaned = safe_float(value)
    if cleaned < 0:
        raise ValueError(f"{field_name} must be non-negative, got {cleaned}")
    return cleaned


def validate_product_ids_known(returned_ids: Iterable[int], allowed_ids: set[int]) -> None:
    for pid in returned_ids:
        if pid not in allowed_ids:
            raise ValueError(f"AI output referenced unknown product_id={pid}")
