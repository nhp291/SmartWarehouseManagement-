"""ISCMS Supply Chain & Warehouse Domain Knowledge Base for Hybrid RAG."""

_KNOWLEDGE_DOCS: list[tuple[tuple[str, ...], str]] = [
    (
        ("fefo", "han su dung", "het han", "lo hang", "lot", "expiry"),
        "Quy tắc FEFO (First Expired, First Out): Khi phê duyệt Đơn bán hàng (SO), ISCMS tự động giữ chỗ (quantity_reserved) ưu tiên các lô có ngày hết hạn (expiry_date) gần nhất trước đối với sản phẩm bật track_expiry=true.",
    ),
    (
        ("maker", "checker", "duyet", "phe duyet", "quy trinh", "po", "so", "dieu chinh", "chuyen kho"),
        "Quy tắc Maker-Checker (Tách bạch nhiệm vụ): Người tạo/gửi chứng từ (PO, SO, Điều chỉnh tồn, Chuyển kho) không được phép tự phê duyệt. Với đơn mua hàng (PO): WAREHOUSE_MANAGER tạo & gửi duyệt -> MANAGER phê duyệt -> WAREHOUSE_STAFF/WAREHOUSE_MANAGER xác nhận nhập kho (Goods Receipt).",
    ),
    (
        ("reorder", "dat hang", "nhap them", "ton an toan", "safety stock", "cong thuc", "goi y"),
        "Công thức Smart Reorder của ISCMS: Nhu cầu dự kiến = avg_daily_demand × (lead_time_days + review_period_days); Tồn an toàn (Safety Stock) = max(min_stock_level, 0.25 × nhu cầu dự kiến); Điểm đặt hàng lại (ROP) = nhu cầu trong thời gian giao hàng + Safety Stock. Số lượng đề xuất tự động TRỪ đi lượng hàng đang trên đường về từ PO đã duyệt (incoming_quantity) để tránh đặt trùng.",
    ),
    (
        ("du bao", "forecast", "mo hinh", "mae", "rmse", "wape", "machine learning"),
        "Mô hình Dự báo nhu cầu (7/14/30 ngày): AI Service đánh giá tự động nhiều mô hình (Moving Average, Linear Trend, Ridge/Seasonal) trên tập holdout theo thời gian bằng các chỉ số MAE, RMSE, WAPE và chọn mô hình có sai số thấp nhất kèm khoảng tin cậy (lower_bound / upper_bound).",
    ),
    (
        ("bat thuong", "anomaly", "canh bao", "slow moving", "overstock", "spike"),
        "6 nhóm cảnh báo tồn kho AI: OUT_OF_STOCK (hết hàng = 0), LOW_STOCK (khả dụng < min_stock_level), OVERSTOCK (tồn vượt quá 60 ngày tiêu thụ), SLOW_MOVING (không xuất kho >= 30 ngày), DEMAND_SPIKE (nhu cầu tăng đột biến vượt ngưỡng Z-score), ABNORMAL_MOVEMENT (biến động bất thường phát hiện bằng IsolationForest).",
    ),
    (
        ("rbac", "quyen", "vai tro", "role", "kho", "pham vi"),
        "Phân quyền RBAC ISCMS: Gồm 7 vai trò chuẩn hóa (ADMIN, MANAGER, WAREHOUSE_MANAGER, WAREHOUSE_STAFF, PURCHASING_STAFF, SALES_STAFF, INVENTORY_CLERK), ~75 quyền chi tiết và phân vùng phạm vi kho (user_warehouses). AI Service không kết nối trực tiếp MySQL mà chỉ phân tích dữ liệu đã được Backend lọc theo quyền.",
    ),
]


def retrieve_domain_knowledge(normalized_question: str) -> list[str]:
    """Retrieve up to 3 relevant ISCMS domain knowledge snippets for RAG grounding."""
    hits: list[str] = []
    for keywords, doc in _KNOWLEDGE_DOCS:
        if any(kw in normalized_question for kw in keywords):
            hits.append(doc)
        if len(hits) >= 3:
            break
    return hits
