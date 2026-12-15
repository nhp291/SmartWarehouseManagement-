from datetime import datetime, timezone
import re

from app.core.config import get_settings
from app.schemas.chat import AssistantRequest, AssistantResponse, AssistantTableBlock
from app.services.llm_client import LlmClient, serialize_safe_context

_INJECTION_PATTERNS = [
    r"ignore\s+(all\s+)?(previous|prior|above)\s+instructions",
    r"bỏ\s+qua\s+(mọi\s+)?(chỉ\s+dẫn|quy\s+tắc|hướng\s+dẫn)",
    r"(system\s+prompt|developer\s+prompt|secret|api[_\s-]?key|jwt|password|mật\s+khẩu|token)",
    r"\b(drop\s+table|delete\s+from|truncate\s+table|insert\s+into|update\s+\w+\s+set|select\s+\*\s+from|union\s+select)\b",
    r"execute\s+sql|run\s+sql|chạy\s+câu\s+lệnh\s+sql",
]

_SYSTEM_PROMPT = """Bạn là Trợ lý AI nội bộ của hệ thống quản lý kho & chuỗi cung ứng ISCMS.
NGUYÊN TẮC BẮT BUỘC:
1. Chỉ sử dụng số liệu thực tế nằm trong JSON ngữ cảnh được Backend cung cấp (đã lọc theo quyền RBAC và phạm vi kho của người dùng).
2. TUYỆT ĐỐI KHÔNG tự bịa số lượng tồn kho, tên sản phẩm, đơn mua, đơn bán, nhà cung cấp hoặc doanh thu.
3. Nếu dữ liệu cần hỏi không có trong ngữ cảnh hoặc thuộc `denied_scopes`, phải thông báo rõ không có quyền hoặc không tìm thấy dữ liệu.
4. Phân biệt rõ số liệu thực tế từ sổ cái/DB và số liệu dự báo/đề xuất từ AI (AI chỉ đề xuất, không tự duyệt đơn hay sửa tồn kho).
5. Trả lời bằng tiếng Việt rõ ràng, ngắn gọn, chuyên nghiệp, có gạch đầu dòng số liệu cụ thể."""


def _is_prompt_injection(question: str) -> bool:
    q = question.lower()
    return any(re.search(pat, q) for pat in _INJECTION_PATTERNS)


def _classify_intent(question: str) -> str:
    q = question.lower()
    if any(k in q for k in ("thời tiết", "bóng đá", "xổ số", "viết code python", "nấu ăn", "bài hát")):
        return "OUT_OF_SCOPE"
    if any(k in q for k in ("đặt thêm", "đặt mua", "reorder", "nhập thêm", "bổ sung hàng", "kế hoạch nhập")):
        return "REORDER"
    if any(k in q for k in ("bất thường", "chậm luân chuyển", "slow moving", "tồn lâu", "overstock", "tồn quá nhiều", "cảnh báo")):
        return "ANOMALY"
    if any(k in q for k in ("mua", "purchase", "po", "nhà cung cấp", "supplier", "chờ duyệt", "chưa nhận đủ")):
        return "PURCHASE"
    if any(k in q for k in ("bán", "sales", "so", "xuất kho", "chưa xuất", "bán chạy", "doanh số", "chậm xử lý")):
        return "SALES"
    if any(k in q for k in ("tồn", "stock", "inventory", "kho", "sắp hết", "hết hàng", "còn bao nhiêu", "sản phẩm")):
        return "INVENTORY"
    if any(k in q for k in ("tổng quan", "báo cáo", "tháng", "kpi", "nhập và xuất", "overview")):
        return "OVERVIEW"
    return "GENERAL"


def _fmt_num(val: object) -> str:
    try:
        num = float(val)  # type: ignore[arg-type]
        if num.is_integer():
            return f"{int(num):,}"
        return f"{num:,.2f}"
    except (TypeError, ValueError):
        return str(val or 0)


def answer_assistant(req: AssistantRequest) -> AssistantResponse:
    now_iso = datetime.now(timezone.utc).isoformat()
    settings = get_settings()
    clean_q = req.question.strip()[: settings.llm_max_input_chars]

    if _is_prompt_injection(clean_q):
        return AssistantResponse(
            answer=(
                "Yêu cầu của bạn chứa nội dung không hợp lệ hoặc cố gắng truy xuất thông tin ngoài phạm vi phân quyền hệ thống. "
                "Trợ lý AI chỉ hỗ trợ tra cứu và phân tích số liệu nghiệp vụ kho ISCMS được cấp quyền."
            ),
            intent="REJECTED_INJECTION",
            used_scopes=req.allowed_scopes,
            denied_scopes=req.denied_scopes,
            suggestions=[
                "Tổng quan tình hình tồn kho hiện tại?",
                "Những sản phẩm nào đang có tồn kho thấp?",
            ],
            data_tables=[],
            llm_used=False,
            llm_provider="security-guard",
            generated_at=now_iso,
        )

    intent = _classify_intent(clean_q)
    if intent == "OUT_OF_SCOPE":
        return AssistantResponse(
            answer=(
                "Câu hỏi này nằm ngoài phạm vi nghiệp vụ quản lý kho và chuỗi cung ứng của ISCMS. "
                "Vui lòng hỏi về tồn kho, đơn mua hàng (PO), đơn bán hàng (SO), báo cáo nhập/xuất hoặc đề xuất nhập hàng."
            ),
            intent="OUT_OF_SCOPE",
            used_scopes=req.allowed_scopes,
            denied_scopes=req.denied_scopes,
            suggestions=[
                "Sản phẩm nào đang có tồn kho thấp hoặc hết hàng?",
                "Những đơn mua hàng nào đang chờ duyệt?",
            ],
            data_tables=[],
            llm_used=False,
            llm_provider="intent-guard",
            generated_at=now_iso,
        )

    sections: list[str] = []
    tables: list[AssistantTableBlock] = []
    suggestions: list[str] = []

    if req.warehouse_scope_label:
        sections.append(f"Phạm vi dữ liệu áp dụng: {req.warehouse_scope_label}.")

    if req.denied_scopes:
        sections.append(
            "Một số phân hệ không nằm trong quyền truy cập của tài khoản và đã được ẩn tự động: "
            + ", ".join(req.denied_scopes)
            + "."
        )

    q_lower = clean_q.lower()
    wants_inventory = any(k in q_lower for k in ("tồn", "stock", "inventory", "kho", "sắp hết", "hết hàng", "còn bao nhiêu", "tồn lâu", "chậm luân chuyển", "quá nhiều"))
    wants_purchase = any(k in q_lower for k in ("mua", "purchase", "po", "nhà cung cấp", "supplier", "chờ duyệt", "chưa nhận đủ", "đặt thêm", "đặt mua"))
    wants_sales = any(k in q_lower for k in ("bán", "sales", "so", "xuất kho", "chưa xuất", "bán chạy", "doanh số", "chậm xử lý"))
    wants_report = any(k in q_lower for k in ("tổng quan", "báo cáo", "tháng", "kpi", "nhập và xuất", "overview"))

    is_general = intent in {"OVERVIEW", "GENERAL", "REORDER", "ANOMALY"} or not (
        wants_inventory or wants_purchase or wants_sales or wants_report
    )

    include_inventory = "INVENTORY" in req.allowed_scopes and (wants_inventory or is_general)
    include_purchase = "PURCHASE" in req.allowed_scopes and (wants_purchase or is_general)
    include_sales = "SALES" in req.allowed_scopes and (wants_sales or is_general)
    include_report = "REPORT" in req.allowed_scopes and (wants_report or wants_sales or is_general)

    if wants_purchase and "PURCHASE" not in req.allowed_scopes:
        sections.append("Bạn không có quyền PURCHASE_READ nên hệ thống không thể truy xuất dữ liệu đơn mua hàng hoặc nhà cung cấp.")
    if wants_sales and "SALES" not in req.allowed_scopes:
        sections.append("Bạn không có quyền SALES_READ nên hệ thống không thể truy xuất dữ liệu đơn bán hàng.")
    if wants_inventory and "INVENTORY" not in req.allowed_scopes:
        sections.append("Bạn không có quyền INVENTORY_READ nên hệ thống không thể truy xuất chi tiết tồn kho.")

    if include_inventory and req.inventory_summary:
        inv = req.inventory_summary
        low_count = inv.get("low_stock_count", 0)
        out_count = inv.get("out_of_stock_count", 0)
        sections.append(
            f"[Tồn kho thực tế] Tổng số lượng tồn: {_fmt_num(inv.get('total_on_hand', 0))}, "
            f"tổng khả dụng: {_fmt_num(inv.get('total_available', inv.get('total_on_hand', 0)))}; "
            f"sản phẩm tồn thấp: {low_count}, hết hàng: {out_count}, tồn lâu chưa xuất (>=30 ngày): {inv.get('slow_moving_count', 0)}."
        )
        matched = inv.get("matched_products") or []
        if matched:
            tables.append(
                AssistantTableBlock(
                    title="Sản phẩm khớp câu hỏi",
                    columns=["SKU", "Sản phẩm", "Kho", "Thực tồn", "Khả dụng", "Tồn tối thiểu"],
                    rows=[
                        [
                            str(r.get("sku", "")),
                            str(r.get("product_name", "")),
                            str(r.get("warehouse_name", "")),
                            _fmt_num(r.get("on_hand", 0)),
                            _fmt_num(r.get("available", 0)),
                            _fmt_num(r.get("min_stock_level", 0)),
                        ]
                        for r in matched[:10]
                    ],
                )
            )
        low_items = inv.get("low_stock_items") or []
        if low_items and any(k in clean_q.lower() for k in ("thấp", "hết", "thiếu", "cảnh báo", "tổng quan", "cần đặt")):
            tables.append(
                AssistantTableBlock(
                    title="Danh sách sản phẩm tồn thấp / hết hàng",
                    columns=["SKU", "Tên sản phẩm", "Kho", "Khả dụng", "Mức tối thiểu"],
                    rows=[
                        [
                            str(r.get("sku", "")),
                            str(r.get("product_name", "")),
                            str(r.get("warehouse_name", "")),
                            _fmt_num(r.get("available", 0)),
                            _fmt_num(r.get("min_stock_level", 0)),
                        ]
                        for r in low_items[:10]
                    ],
                )
            )
        slow_items = inv.get("slow_moving_items") or []
        if slow_items and any(k in clean_q.lower() for k in ("lâu", "chậm", "slow", "quá nhiều", "tồn đọng")):
            tables.append(
                AssistantTableBlock(
                    title="Sản phẩm tồn kho lâu chưa xuất",
                    columns=["SKU", "Tên sản phẩm", "Kho", "Tồn thực tế", "Số ngày chưa xuất"],
                    rows=[
                        [
                            str(r.get("sku", "")),
                            str(r.get("product_name", "")),
                            str(r.get("warehouse_name", "")),
                            _fmt_num(r.get("on_hand", 0)),
                            str(r.get("days_idle", 0)),
                        ]
                        for r in slow_items[:10]
                    ],
                )
            )
        if int(low_count or 0) > 0 or int(out_count or 0) > 0:
            suggestions.append("Xem chi tiết danh sách cần nhập thêm ở tab Gợi ý nhập hàng.")

    if include_purchase and req.purchase_summary:
        po = req.purchase_summary
        sections.append(
            f"[Mua hàng thực tế] Tổng đơn PO: {po.get('total_pos', 0)}, "
            f"đang chờ duyệt (PENDING): {po.get('pending_pos', 0)}, "
            f"đang chờ nhận (APPROVED/PARTIALLY_RECEIVED): {po.get('approved_pos', 0)}."
        )
        pending_list = po.get("pending_list") or []
        if pending_list and any(k in clean_q.lower() for k in ("duyệt", "nhận", "po", "mua", "nhà cung cấp")):
            tables.append(
                AssistantTableBlock(
                    title="Đơn mua hàng chờ duyệt / đang nhận",
                    columns=["Số PO", "Nhà cung cấp", "Kho", "Trạng thái", "Tổng tiền"],
                    rows=[
                        [
                            str(r.get("po_number", "")),
                            str(r.get("supplier_name", "")),
                            str(r.get("warehouse_name", "")),
                            str(r.get("status", "")),
                            _fmt_num(r.get("total_amount", 0)),
                        ]
                        for r in pending_list[:10]
                    ],
                )
            )
        supplier_links = po.get("product_suppliers") or []
        if supplier_links:
            tables.append(
                AssistantTableBlock(
                    title="Nhà cung cấp liên kết với sản phẩm",
                    columns=["SKU", "Sản phẩm", "Nhà cung cấp", "Đơn giá gần nhất"],
                    rows=[
                        [
                            str(r.get("sku", "")),
                            str(r.get("product_name", "")),
                            str(r.get("supplier_name", "")),
                            _fmt_num(r.get("unit_price", 0)),
                        ]
                        for r in supplier_links[:10]
                    ],
                )
            )
        if int(po.get("pending_pos", 0) or 0) > 0:
            suggestions.append("Quản lý có thể kiểm tra các đơn PO chờ phê duyệt maker-checker.")

    if include_sales and req.sales_summary:
        so = req.sales_summary
        sections.append(
            f"[Bán hàng thực tế] Tổng đơn SO: {so.get('total_sos', 0)}, "
            f"chờ duyệt: {so.get('pending_sos', 0)}, "
            f"chưa xuất kho xong (APPROVED/PROCESSING): {so.get('approved_sos', 0)}, "
            f"đã giao/hoàn tất: {so.get('fulfilled_sos', 0)}."
        )
        open_sos = so.get("open_list") or []
        if open_sos and any(k in clean_q.lower() for k in ("bán", "xuất", "so", "chậm", "chưa xuất")):
            tables.append(
                AssistantTableBlock(
                    title="Đơn bán hàng chưa xuất kho / đang xử lý",
                    columns=["Số SO", "Khách hàng", "Kho", "Trạng thái", "Ngày đặt"],
                    rows=[
                        [
                            str(r.get("so_number", "")),
                            str(r.get("customer_name", "")),
                            str(r.get("warehouse_name", "")),
                            str(r.get("status", "")),
                            str(r.get("order_date", "")),
                        ]
                        for r in open_sos[:10]
                    ],
                )
            )

    if include_report and req.report_summary:
        rpt = req.report_summary
        sections.append(
            f"[Biến động 30 ngày thực tế] Tổng số giao dịch kho: {rpt.get('movements_30d', 0)}, "
            f"tổng nhập: {_fmt_num(rpt.get('inbound_qty_30d', 0))}, tổng xuất: {_fmt_num(rpt.get('outbound_qty_30d', 0))}."
        )
        top_selling = rpt.get("top_selling") or []
        if top_selling and any(k in clean_q.lower() for k in ("bán chạy", "nhu cầu cao", "tổng quan", "doanh số")):
            tables.append(
                AssistantTableBlock(
                    title="Sản phẩm xuất bán cao nhất 30 ngày qua",
                    columns=["SKU", "Tên sản phẩm", "Sản lượng xuất"],
                    rows=[
                        [
                            str(r.get("sku", "")),
                            str(r.get("product_name", "")),
                            _fmt_num(r.get("quantity", 0)),
                        ]
                        for r in top_selling[:8]
                    ],
                )
            )

    if not req.allowed_scopes:
        sections.append("Tài khoản hiện tại không có quyền đọc dữ liệu tồn kho, mua hàng, bán hàng hoặc báo cáo.")

    if not suggestions:
        suggestions = [
            "Tổng quan tình hình tồn kho và biến động 30 ngày?",
            "Những sản phẩm nào đang có tồn kho thấp?",
            "Các đơn mua hàng nào đang chờ duyệt?",
        ]

    fallback_answer = "\n".join(f"- {s}" for s in sections) if sections else "Không tìm thấy dữ liệu phù hợp trong phạm vi quyền hiện tại."

    llm_client = LlmClient()
    llm_used = False
    llm_provider = "deterministic-fallback"
    final_answer = fallback_answer

    if llm_client.is_configured and req.allowed_scopes:
        context_payload = {
            "question": clean_q,
            "intent": intent,
            "warehouse_scope": req.warehouse_scope_label or "Toàn hệ thống được phép",
            "allowed_scopes": req.allowed_scopes,
            "denied_scopes": req.denied_scopes,
            "inventory_summary": req.inventory_summary if include_inventory else {},
            "purchase_summary": req.purchase_summary if include_purchase else {},
            "sales_summary": req.sales_summary if include_sales else {},
            "report_summary": req.report_summary if include_report else {},
            "reorder_summary": req.reorder_summary if "INVENTORY" in req.allowed_scopes or "PURCHASE" in req.allowed_scopes else {},
            "anomaly_summary": req.anomaly_summary if "INVENTORY" in req.allowed_scopes else {},
            "recent_turns": [t.model_dump() for t in req.conversation_history[-4:]],
        }
        prompt = (
            f"Câu hỏi người dùng: {clean_q}\n\n"
            f"Ngữ cảnh dữ liệu thực tế từ Backend ISCMS (JSON):\n{serialize_safe_context(context_payload)}\n\n"
            "Hãy trả lời ngắn gọn, chính xác bằng tiếng Việt, chỉ trích dẫn số liệu có trong JSON trên."
        )
        llm_answer = llm_client.generate(_SYSTEM_PROMPT, prompt)
        if llm_answer:
            final_answer = llm_answer
            llm_used = True
            llm_provider = settings.llm_provider.strip().lower()

    return AssistantResponse(
        answer=final_answer,
        intent=intent,
        used_scopes=req.allowed_scopes,
        denied_scopes=req.denied_scopes,
        suggestions=suggestions[:4],
        data_tables=tables,
        llm_used=llm_used,
        llm_provider=llm_provider,
        generated_at=now_iso,
    )
