import json
import logging
import httpx

from app.core.config import get_settings

logger = logging.getLogger("iscms.ai.llm")


class LlmClient:
    """Configurable LLM provider adapter with strict timeouts and safe fallback."""

    def __init__(self) -> None:
        self.settings = get_settings()

    @property
    def is_configured(self) -> bool:
        provider = self.settings.llm_provider.strip().lower()
        if provider == "ollama":
            return True
        return provider in {"openai", "openai-compatible", "gemini"} and bool(
            self.settings.llm_api_key.strip()
        )

    def generate(self, system_prompt: str, user_prompt: str) -> str | None:
        if not self.is_configured:
            return None

        provider = self.settings.llm_provider.strip().lower()
        base_timeout = max(2.0, float(self.settings.llm_timeout_seconds))
        timeout = max(45.0, base_timeout) if provider == "ollama" else base_timeout

        try:
            if provider in {"openai", "openai-compatible", "ollama"}:
                return self._call_openai_compatible(system_prompt, user_prompt, timeout, is_ollama=(provider == "ollama"))
            if provider == "gemini":
                return self._call_gemini(system_prompt, user_prompt, timeout)
        except Exception as exc:
            # Never log credentials or raise upstream LLM outages to break analytics
            logger.warning("LLM provider '%s' unavailable: %s - %s", provider, type(exc).__name__, str(exc)[:200])
            return None

        return None

    def generate_with_image(
        self, system_prompt: str, user_prompt: str, image_base64: str, mime_type: str = "image/jpeg"
    ) -> str | None:
        if not self.is_configured or not image_base64:
            return None
        provider = self.settings.llm_provider.strip().lower()
        timeout = max(25.0, float(self.settings.llm_timeout_seconds))
        try:
            if provider == "gemini":
                model = self.settings.llm_model.strip() or "gemini-2.0-flash"
                base_url = (
                    self.settings.llm_base_url.strip().rstrip("/")
                    or "https://generativelanguage.googleapis.com/v1beta"
                )
                url = f"{base_url}/models/{model}:generateContent"
                headers = {
                    "Content-Type": "application/json",
                    "x-goog-api-key": self.settings.llm_api_key.strip(),
                }
                payload = {
                    "systemInstruction": {"parts": [{"text": system_prompt}]},
                    "contents": [
                        {
                            "role": "user",
                            "parts": [
                                {"text": user_prompt},
                                {"inlineData": {"mimeType": mime_type, "data": image_base64}},
                            ],
                        }
                    ],
                    "generationConfig": {"temperature": 0.1, "maxOutputTokens": self.settings.llm_max_tokens},
                }
                with httpx.Client(timeout=timeout) as client:
                    resp = client.post(url, headers=headers, json=payload)
                    resp.raise_for_status()
                    data = resp.json()
                candidates = data.get("candidates") or []
                if not candidates:
                    return None
                parts = (candidates[0].get("content") or {}).get("parts") or []
                text = "".join(
                    p.get("text", "") for p in parts if isinstance(p, dict) and isinstance(p.get("text"), str)
                ).strip()
                return text or None

            if provider in {"openai", "openai-compatible"}:
                base_url = self.settings.llm_base_url.strip().rstrip("/") or "https://api.openai.com/v1"
                url = f"{base_url}/chat/completions"
                headers = {
                    "Content-Type": "application/json",
                    "Authorization": f"Bearer {self.settings.llm_api_key.strip()}",
                }
                payload = {
                    "model": self.settings.llm_model.strip() or "gpt-4o-mini",
                    "temperature": 0.1,
                    "max_tokens": self.settings.llm_max_tokens,
                    "messages": [
                        {"role": "system", "content": system_prompt},
                        {
                            "role": "user",
                            "content": [
                                {"type": "text", "text": user_prompt},
                                {
                                    "type": "image_url",
                                    "image_url": {"url": f"data:{mime_type};base64,{image_base64}"},
                                },
                            ],
                        },
                    ],
                }
                with httpx.Client(timeout=timeout) as client:
                    resp = client.post(url, headers=headers, json=payload)
                    resp.raise_for_status()
                    data = resp.json()
                choices = data.get("choices") or []
                if not choices:
                    return None
                content = (choices[0].get("message") or {}).get("content")
                return content.strip() if isinstance(content, str) and content.strip() else None
        except Exception as exc:
            logger.warning("Vision LLM call failed: %s - %s", type(exc).__name__, str(exc)[:200])
            return None
        return None

    def _call_openai_compatible(
        self, system_prompt: str, user_prompt: str, timeout: float, *, is_ollama: bool = False
    ) -> str | None:
        default_base = "http://localhost:11434/v1" if is_ollama else "https://api.openai.com/v1"
        base_url = self.settings.llm_base_url.strip().rstrip("/") or default_base
        url = f"{base_url}/chat/completions"
        headers = {"Content-Type": "application/json"}
        api_key = self.settings.llm_api_key.strip()
        if api_key:
            headers["Authorization"] = f"Bearer {api_key}"
        default_model = "qwen2.5:7b" if is_ollama else "gpt-4o-mini"
        payload = {
            "model": self.settings.llm_model.strip() or default_model,
            "temperature": 0.2,
            "max_tokens": self.settings.llm_max_tokens,
            "messages": [
                {"role": "system", "content": system_prompt},
                {"role": "user", "content": user_prompt},
            ],
        }
        with httpx.Client(timeout=timeout) as client:
            resp = client.post(url, headers=headers, json=payload)
            resp.raise_for_status()
            data = resp.json()
        choices = data.get("choices") or []
        if not choices:
            return None
        message = choices[0].get("message") or {}
        content = message.get("content")
        return content.strip() if isinstance(content, str) and content.strip() else None

    def _call_gemini(
        self, system_prompt: str, user_prompt: str, timeout: float
    ) -> str | None:
        model = self.settings.llm_model.strip() or "gemini-2.0-flash"
        base_url = (
            self.settings.llm_base_url.strip().rstrip("/")
            or "https://generativelanguage.googleapis.com/v1beta"
        )
        url = f"{base_url}/models/{model}:generateContent"
        headers = {
            "Content-Type": "application/json",
            "x-goog-api-key": self.settings.llm_api_key.strip(),
        }
        payload = {
            "systemInstruction": {"parts": [{"text": system_prompt}]},
            "contents": [{"role": "user", "parts": [{"text": user_prompt}]}],
            "generationConfig": {
                "temperature": 0.1,
                "maxOutputTokens": self.settings.llm_max_tokens,
            },
        }
        with httpx.Client(timeout=timeout) as client:
            resp = client.post(url, headers=headers, json=payload)
            resp.raise_for_status()
            data = resp.json()
        candidates = data.get("candidates") or []
        if not candidates:
            return None
        parts = (candidates[0].get("content") or {}).get("parts") or []
        text = "".join(
            p.get("text", "") for p in parts if isinstance(p, dict) and isinstance(p.get("text"), str)
        ).strip()
        return text or None


def serialize_safe_context(context: dict) -> str:
    return json.dumps(context, ensure_ascii=False, default=str)[:9000]
