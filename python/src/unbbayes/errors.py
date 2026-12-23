"""The errors the client raises: one class, carrying REST v1's error model (ADR #1315 section 3).

Every non-2xx answer from the server becomes an :class:`UnBBayesError` with the server's ``code``
(``unknown_network``, ``stale_version``, ``rate_limited``...), its message and hint, the action it
was about and the ``details``. The client never hides a server error behind a generic one.
"""

from __future__ import annotations

from typing import Any


class UnBBayesError(Exception):
    """An error the server answered, or one the client found before sending.

    Attributes:
        code: REST v1's machine-readable code, e.g. ``"stale_version"``.
        message: what went wrong, in the server's words.
        hint: what to do about it, when the server gave one.
        action: the action the error is about, if any.
        details: extra fields, e.g. ``{"retryAfterSeconds": 1}``.
        status: the HTTP status, or ``None`` for an error found by the client.
    """

    def __init__(
        self,
        code: str,
        message: str,
        *,
        hint: str | None = None,
        action: str | None = None,
        details: dict[str, Any] | None = None,
        status: int | None = None,
    ) -> None:
        super().__init__(f"{code}: {message}" + (f" ({hint})" if hint else ""))
        self.code = code
        self.message = message
        self.hint = hint
        self.action = action
        self.details = details or {}
        self.status = status

    @classmethod
    def from_response(cls, status: int, body: Any) -> UnBBayesError:
        """Builds the error from an answer's body; a body without a code is kept as text."""
        if isinstance(body, dict) and isinstance(body.get("code"), str):
            return cls(
                body["code"],
                str(body.get("message", "")),
                hint=body.get("hint"),
                action=body.get("action"),
                details=body.get("details") if isinstance(body.get("details"), dict) else None,
                status=status,
            )
        return cls("http_error", f"HTTP {status}: {str(body)[:200]}", status=status)
