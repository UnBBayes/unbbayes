"""The HTTP layer: one :class:`Client` per server, speaking REST v1 (``/api/v1``).

What it adds over plain HTTP calls:

* **Errors** become :class:`~unbbayes.errors.UnBBayesError` with REST v1's code, message and hint.
* **Safe retries.** Every edit carries an ``Idempotency-Key`` (a UUID). A ``429`` or ``503`` with
  ``Retry-After``, or a dropped connection, is retried with the *same* key, so the server applies
  the edit at most once and a retry gets the first result (ADR #1315 section 2).
* **Versions.** An edit may send ``If-Match`` with the version it expects, and gets ``412
  stale_version`` if the network has moved on.
* **Tokens** are sent as ``Authorization: Bearer``. A server with ``auth.mode=off`` ignores them, so
  the same client works against a local server and the public instance. The client never prints,
  logs or saves a token.
"""

from __future__ import annotations

import atexit
import os
import threading
import time
import uuid
import weakref
from collections.abc import Callable, Mapping
from pathlib import Path
from typing import Any

import httpx

from .errors import UnBBayesError

#: The server used when neither ``url`` nor ``UNBBAYES_URL`` names one.
DEFAULT_URL = "http://localhost:8080"

#: REST v1's prefix.
PREFIX = "/api/v1"

#: Statuses worth retrying: the server asked the caller to wait.
RETRY_STATUSES = frozenset({429, 503})


class Client:
    """A connection to one UnBBayes web server.

    Args:
        url: the server's base URL. Defaults to ``UNBBAYES_URL``, then ``http://localhost:8080``.
        token: a personal API token; defaults to ``UNBBAYES_TOKEN``. Not needed with auth off.
        retries: how many times a retryable failure is tried again.
        timeout: seconds per request.
        transport: an ``httpx`` transport, for tests (``httpx.MockTransport``).
        sleep: the function that waits between retries, for tests.
    """

    def __init__(
        self,
        url: str | None = None,
        *,
        token: str | None = None,
        retries: int = 3,
        timeout: float = 60.0,
        transport: httpx.BaseTransport | None = None,
        sleep: Callable[[float], None] = time.sleep,
    ) -> None:
        self.url = (url or os.environ.get("UNBBAYES_URL") or DEFAULT_URL).rstrip("/")
        token = token if token is not None else os.environ.get("UNBBAYES_TOKEN")
        headers = {"Accept": "application/json"}
        if token:
            headers["Authorization"] = f"Bearer {token}"
        self.retries = retries
        self._sleep = sleep
        self._http = httpx.Client(
            base_url=self.url, headers=headers, timeout=timeout, transport=transport
        )

    def __repr__(self) -> str:
        # never the token
        return f"Client({self.url!r})"

    def close(self) -> None:
        """Closes the connection pool."""
        self._http.close()

    @property
    def closed(self) -> bool:
        """Whether :meth:`close` has run; a closed client sends nothing more."""
        return self._http.is_closed

    def __enter__(self) -> Client:
        return self

    def __exit__(self, *exc: object) -> None:
        self.close()

    # --- networks -------------------------------------------------------------------------------

    def create(self, name: str | None = None) -> dict[str, Any]:
        """Creates an empty network (``POST /api/v1/networks``); returns its view."""
        return self._json("POST", "/networks", json={"name": name} if name else {})

    def import_file(self, path: str | Path, content: bytes | None = None) -> dict[str, Any]:
        """Imports a ``.net``, ``.dne`` or XMLBIF file: ``POST /api/v1/networks/import``."""
        path = Path(path)
        data = path.read_bytes() if content is None else content
        return self._json(
            "POST",
            "/networks/import",
            files={"file": (path.name, data, "application/octet-stream")},
        )

    def network(self, network_id: str) -> dict[str, Any]:
        """The network document: ``GET /api/v1/networks/{id}``."""
        return self._json("GET", f"/networks/{network_id}")

    def delete(self, network_id: str, owner_token: str | None = None) -> None:
        """Deletes a network: ``DELETE /api/v1/networks/{id}``."""
        headers = {"X-Owner-Token": owner_token} if owner_token else None
        self._send("DELETE", f"/networks/{network_id}", headers=headers)

    # --- actions --------------------------------------------------------------------------------

    def run(
        self,
        network_id: str,
        action: str,
        args: Mapping[str, Any] | None = None,
        *,
        if_match: int | str | None = None,
    ) -> dict[str, Any]:
        """Runs one action: ``POST /api/v1/networks/{id}/actions/{action}``.

        Returns the whole answer (``{"version", "data", ...}``). ``if_match`` is a version number
        (sent as ``"N"``), an ETag the server sent, or ``"*"``.
        """
        headers = {"Idempotency-Key": str(uuid.uuid4())}
        if if_match is not None:
            headers["If-Match"] = f'"{if_match}"' if isinstance(if_match, int) else str(if_match)
        return self._json(
            "POST",
            f"/networks/{network_id}/actions/{action}",
            json=dict(args or {}),
            headers=headers,
        )

    def batch(
        self, network_id: str, actions: list[Mapping[str, Any]], **kwargs: Any
    ) -> dict[str, Any]:
        """Runs several actions as one, all or nothing: the ``batch`` action (at most 200 calls)."""
        return self.run(network_id, "batch", {"actions": [dict(a) for a in actions]}, **kwargs)

    def actions(self) -> list[dict[str, Any]]:
        """The action catalogue: ``GET /api/v1/actions``."""
        return self._json("GET", "/actions")

    # --- plumbing -------------------------------------------------------------------------------

    def _json(self, method: str, path: str, **kwargs: Any) -> Any:
        response = self._send(method, path, **kwargs)
        return response.json() if response.content else None

    def _send(self, method: str, path: str, **kwargs: Any) -> httpx.Response:
        """Sends one request, retrying a 429/503 or a dropped connection with the same headers.

        The same headers mean the same ``Idempotency-Key``, so an edit is never applied twice. A
        connection error is retried only when that is safe (:func:`_safe_to_retry`).
        """
        attempt = 0
        while True:
            try:
                response = self._http.request(method, PREFIX + path, **kwargs)
            except httpx.TransportError as e:
                if attempt >= self.retries or not _safe_to_retry(e, method, kwargs.get("headers")):
                    raise UnBBayesError("connection_failed", f"{self.url}: {e}") from e
                self._sleep(min(2.0**attempt, 10.0))
                attempt += 1
                continue
            if response.status_code < 400:
                return response
            if response.status_code in RETRY_STATUSES and attempt < self.retries:
                self._sleep(_retry_after(response, attempt))
                attempt += 1
                continue
            try:
                body: Any = response.json()
            except ValueError:
                body = response.text
            raise UnBBayesError.from_response(response.status_code, body)


#: Transport errors raised before the request reached the server: nothing was applied.
NOT_SENT = (httpx.ConnectError, httpx.ConnectTimeout, httpx.PoolTimeout)

#: Methods that change nothing, so sending them twice is harmless.
SAFE_METHODS = frozenset({"GET", "HEAD"})


def _safe_to_retry(
    error: httpx.TransportError, method: str, headers: Mapping[str, str] | None
) -> bool:
    """Whether a request that failed with ``error`` may be sent again.

    Yes when it never reached the server, when it only reads, or when it carries an
    ``Idempotency-Key`` (the server then applies it at most once). Otherwise no: a read timeout
    on ``create`` or ``import_file``, which carry no key, may have created the network already,
    and a retry would create a second one.
    """
    if isinstance(error, NOT_SENT) or method.upper() in SAFE_METHODS:
        return True
    return any(name.lower() == "idempotency-key" for name in (headers or {}))


def _retry_after(response: httpx.Response, attempt: int) -> float:
    """``Retry-After`` in seconds (capped at 60), or a backoff when it is missing or a date."""
    value = response.headers.get("Retry-After", "")
    try:
        return min(max(float(value), 0.0), 60.0)
    except ValueError:
        return min(2.0**attempt, 10.0)


# --- clients the package makes for the caller (#2102) ----------------------------------------
#
# ``unbbayes.open(path)`` and ``unbbayes.new(name)`` with no ``client``, and ``Server.client()``,
# make a Client the caller never sees as theirs, so nobody would close it: Python then reports one
# ``ResourceWarning: unclosed <socket.socket ...>`` per pool at exit (hidden by default, shown with
# ``-W default``, ``-X dev`` or under pytest). The package keeps track of those clients and closes
# them when the interpreter exits. A Client the caller builds is theirs to close
# (``with Client() as c:``).

#: The shared default clients, one per (URL, token), for calls that name no client.
_defaults: dict[tuple[str, str | None], Client] = {}
_defaults_lock = threading.Lock()

#: Every client the package made for the caller; weak, so a dropped one is not kept alive.
_managed: weakref.WeakSet[Client] = weakref.WeakSet()


def default_client() -> Client:
    """The client for calls that name none: one per server URL and token, shared by the process.

    The URL is ``UNBBAYES_URL`` (default ``http://localhost:8080``) and the token
    ``UNBBAYES_TOKEN``, read on each call, so changing either gives a new client. The client is
    made on first use and closed when Python exits; if the caller closes it, the next call makes
    a fresh one.
    """
    url = (os.environ.get("UNBBAYES_URL") or DEFAULT_URL).rstrip("/")
    token = os.environ.get("UNBBAYES_TOKEN")
    key = (url, token)
    with _defaults_lock:
        client = _defaults.get(key)
        if client is None or client.closed:
            client = manage(Client(url, token=token))
            _defaults[key] = client
        return client


def manage(client: Client) -> Client:
    """Marks ``client`` as made by the package for the caller, so it is closed at exit."""
    _managed.add(client)
    return client


def _close_managed() -> None:
    """Closes every client the package made for the caller (registered with :mod:`atexit`)."""
    for client in list(_managed):
        client.close()
    with _defaults_lock:
        _defaults.clear()


atexit.register(_close_managed)
