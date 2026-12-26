"""ISCMS Supply Chain & Warehouse Domain Knowledge Base for Hybrid RAG (BM25-lite + keyword scoring)."""

import math
import re
from collections import Counter

_KNOWLEDGE_DOCS: list[dict[str, object]] = [
    {
        "id": "fefo",
        "keywords": ("fefo", "han su dung", "het han", "lo hang", "lot", "expiry", "huy hang"),
        "text": (
            "Quy tắc FEFO (First Expired, First Out): Khi phê duyệt Đơn bán hàng (SO), ISCMS tự động giữ chỗ "
            "(quantity_reserved) ưu tiên các lô có ngày hết hạn (expiry_date) gần nhất trước đối với sản phẩm bật track_expiry=true. "
            "Mô-đun Expiry Risk AI dự báo phần tồn lô không kịp tiêu thụ trước ngày hết hạn để gợi ý xả hàng hoặc điều chuyển kho."
        ),
    },
    {
        "id": "maker_checker",
        "keywords": ("maker", "checker", "duyet", "phe duyet", "quy trinh", "po", "so", "dieu chinh", "chuyen kho"),
        "text": (
            "Quy tắc Maker-Checker (Tách bạch nhiệm vụ): Người tạo/gửi chứng từ (PO, SO, Điều chỉnh tồn, Chuyển kho) "
            "không được phép tự phê duyệt. AI Copilot có thể sinh bản nháp đề xuất (Draft PO / Transfer) nhưng con người luôn là người tạo và phê duyệt."
        ),
    },
    {
        "id": "reorder",
        "keywords": ("reorder", "dat hang", "nhap them", "ton an toan", "safety stock", "rop", "eoq", "moq"),
        "text": (
            "Công thức Smart Reorder nâng cao của ISCMS: Tồn an toàn động (Dynamic Safety Stock) = Z × sqrt(LT × σ_D² + D² × σ_LT²), "
            "kết hợp EOQ (số lượng đặt hàng kinh tế), MOQ và tự động TRỪ đi lượng hàng đang trên đường về từ PO đã duyệt (incoming_quantity)."
        ),
    },
    {
        "id": "forecast",
        "keywords": ("du bao", "forecast", "mo hinh", "mae", "rmse", "wape", "croston", "holt", "cold start"),
        "text": (
            "Mô hình Dự báo nhu cầu đa thuật toán (7/14/30 ngày): AI Service tự động so sánh Moving Average, Weighted MA, "
            "Exponential Smoothing, Holt Damped Trend, Croston SBA (cho nhu cầu gián đoạn nhiều số 0), Weekly Seasonal và Ridge Trend "
            "trên tập holdout theo thời gian. SKU mới chưa có lịch sử dùng Category Cold-Start."
        ),
    },
    {
        "id": "anomaly",
        "keywords": ("bat thuong", "anomaly", "canh bao", "slow moving", "overstock", "spike", "isolation forest"),
        "text": (
            "6 nhóm cảnh báo tồn kho AI: OUT_OF_STOCK, LOW_STOCK, OVERSTOCK, SLOW_MOVING, DEMAND_ANOMALY (Z-score), "
            "và ABNORMAL_MOVEMENT (IsolationForest đa chiều chuẩn hóa theo từng SKU + loại giao dịch + khung giờ)."
        ),
    },
    {
        "id": "rebalancing",
        "keywords": ("dieu chuyen", "rebalance", "chuyen kho", "can bang ton", "lien kho", "transfer"),
        "text": (
            "Điều chuyển tồn kho liên kho (Inter-Warehouse Rebalancing): AI tự động ghép kho đang dư thừa (Overstock/Slow-moving) "
            "với kho đang thiếu hàng cùng SKU để đề xuất phiếu StockTransfer nội bộ, giảm chi phí mua mới và tránh hủy hàng."
        ),
    },
    {
        "id": "abc_xyz",
        "keywords": ("abc", "xyz", "phan loai", "kiem ke", "cycle count", "stocktake", "pareto"),
        "text": (
            "Phân loại ABC-XYZ: Kết hợp tỷ trọng giá trị tiêu thụ (A: 80%, B: 15%, C: 5%) và hệ số biến động nhu cầu CV "
            "(X: ổn định <0.5, Y: biến động 0.5-1.0, Z: thất thường >1.0) để đề xuất tần suất kiểm kê tuần hoàn (Cycle Counting) và Service Level."
        ),
    },
    {
        "id": "supplier_scorecard",
        "keywords": ("nha cung cap", "supplier", "otif", "lead time", "cham diem", "scorecard", "giao tre"),
        "text": (
            "Supplier Scorecard & Lead-Time AI: Tính điểm OTIF (giao đúng hạn & đủ lượng), Fill Rate, biến động giá và độ lệch chuẩn "
            "thời gian giao hàng thực tế từ lịch sử PO/GoodsReceipt để xếp hạng NCC (Tier A/B/C/D) và hiệu chỉnh tồn an toàn."
        ),
    },
    {
        "id": "what_if",
        "keywords": ("what if", "mo phong", "kich ban", "stress test", "tet", "cao diem", "vo ton"),
        "text": (
            "Mô phỏng kịch bản What-If: Cho phép giả lập tăng/giảm nhu cầu (ví dụ +30%) và trễ lead-time (+5 ngày) "
            "để dự đoán SKU nào sẽ vỡ tồn trước và ước tính ngân sách nhập bổ sung cần chuẩn bị."
        ),
    },
    {
        "id": "shrinkage",
        "keywords": ("that thoat", "shrinkage", "gian lan", "chenh lech", "dieu chinh am", "audit"),
        "text": (
            "Audit & Shrinkage Intelligence: Phân tích lịch sử điều chỉnh tồn âm và chênh lệch kiểm kê theo kho, SKU và nhân sự "
            "để phát hiện sớm mẫu hình thất thoát lặp lại bất thường."
        ),
    },
    {
        "id": "rbac",
        "keywords": ("rbac", "quyen", "vai tro", "role", "kho", "pham vi"),
        "text": (
            "Phân quyền RBAC ISCMS: Gồm 7 vai trò chuẩn hóa, ~75 quyền chi tiết và phân vùng phạm vi kho (user_warehouses). "
            "AI Service không kết nối trực tiếp MySQL mà chỉ phân tích dữ liệu đã được Backend lọc theo quyền."
        ),
    },
]

_TOKEN_RE = re.compile(r"[a-z0-9_]+")


def _tokenize(text: str) -> list[str]:
    return _TOKEN_RE.findall(text.lower())


def retrieve_domain_knowledge(normalized_question: str, top_k: int = 3) -> list[str]:
    """Hybrid BM25-lite + keyword-boost retrieval over ISCMS domain SOP knowledge."""
    q_tokens = _tokenize(normalized_question)
    if not q_tokens:
        return []

    num_docs = len(_KNOWLEDGE_DOCS)
    doc_tokens_list = [_tokenize(str(d["text"])) for d in _KNOWLEDGE_DOCS]
    avg_len = sum(len(t) for t in doc_tokens_list) / max(1, num_docs)

    df: Counter[str] = Counter()
    for tokens in doc_tokens_list:
        for tok in set(tokens):
            df[tok] += 1

    scored: list[tuple[float, str]] = []
    k1, b = 1.2, 0.75
    for doc, tokens in zip(_KNOWLEDGE_DOCS, doc_tokens_list):
        tf = Counter(tokens)
        dl = len(tokens)
        score = 0.0
        for qt in q_tokens:
            if qt in tf:
                idf = math.log((num_docs - df[qt] + 0.5) / (df[qt] + 0.5) + 1.0)
                freq = tf[qt]
                score += idf * (freq * (k1 + 1.0)) / (freq + k1 * (1.0 - b + b * dl / max(1.0, avg_len)))
        # Exact domain phrase boost
        keywords = doc["keywords"]
        if isinstance(keywords, tuple):
            for kw in keywords:
                if kw in normalized_question:
                    score += 2.5
        if score > 0.5:
            scored.append((score, str(doc["text"])))

    scored.sort(key=lambda x: x[0], reverse=True)
    return [text for _, text in scored[:top_k]]
