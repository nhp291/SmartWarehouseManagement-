from typing import Any
from pydantic import BaseModel, Field


class ChatHistoryTurn(BaseModel):
    role: str
    content: str


class AssistantTableBlock(BaseModel):
    title: str
    columns: list[str]
    rows: list[list[str]]


class AssistantAction(BaseModel):
    action_type: str  # DRAFT_PO | DRAFT_TRANSFER | OPEN_TAB | NAVIGATE
    label: str
    route: str
    payload: dict[str, Any] = Field(default_factory=dict)


class AssistantRequest(BaseModel):
    question: str = Field(min_length=1, max_length=1200)
    allowed_scopes: list[str] = Field(default_factory=list)
    denied_scopes: list[str] = Field(default_factory=list)
    inventory_summary: dict[str, Any] = Field(default_factory=dict)
    purchase_summary: dict[str, Any] = Field(default_factory=dict)
    sales_summary: dict[str, Any] = Field(default_factory=dict)
    report_summary: dict[str, Any] = Field(default_factory=dict)
    forecast_summary: dict[str, Any] = Field(default_factory=dict)
    reorder_summary: dict[str, Any] = Field(default_factory=dict)
    anomaly_summary: dict[str, Any] = Field(default_factory=dict)
    conversation_history: list[ChatHistoryTurn] = Field(default_factory=list)
    warehouse_scope_label: str | None = None


class AssistantResponse(BaseModel):
    answer: str
    intent: str = "GENERAL"
    used_scopes: list[str]
    denied_scopes: list[str]
    suggestions: list[str]
    data_tables: list[AssistantTableBlock] = Field(default_factory=list)
    proposed_actions: list[AssistantAction] = Field(default_factory=list)
    llm_used: bool = False
    llm_provider: str = "deterministic-fallback"
    generated_at: str
