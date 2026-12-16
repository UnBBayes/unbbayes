"""Clients the package makes for the caller are closed, so no socket is left open (#2102).

``unbbayes.open(path)`` and ``unbbayes.new(name)`` with no ``client``, and ``Server.client()``,
make a :class:`~unbbayes.Client` the caller never closes. Before #2102, Python reported one
``ResourceWarning: unclosed <socket.socket ...>`` per network at exit when warnings were shown
(``-W default``, ``-X dev``, pytest). The last test runs the README's first-snippet pattern in a
fresh interpreter against a small stand-in server and fails on any such warning.
"""

from __future__ import annotations

import subprocess
import sys
import textwrap

import httpx
import pytest

import unbbayes
from unbbayes import client as client_module
from unbbayes import network as network_module
from unbbayes import server


@pytest.fixture
def fresh_defaults(monkeypatch: pytest.MonkeyPatch) -> None:
    """No shared default client left from another test, and no server named by the environment."""
    monkeypatch.setattr(client_module, "_defaults", {})
    for name in ("UNBBAYES_URL", "UNBBAYES_TOKEN"):
        monkeypatch.delenv(name, raising=False)


def test_the_default_client_is_shared_until_it_is_closed(fresh_defaults: None) -> None:
    first = client_module.default_client()
    assert client_module.default_client() is first
    assert first.url == client_module.DEFAULT_URL

    first.close()
    second = client_module.default_client()
    assert second is not first  # a closed default is replaced, not reused
    assert not second.closed
    second.close()


def test_the_default_client_follows_unbbayes_url(
    fresh_defaults: None, monkeypatch: pytest.MonkeyPatch
) -> None:
    a = client_module.default_client()
    monkeypatch.setenv("UNBBAYES_URL", "http://other.test:9090/")
    b = client_module.default_client()
    assert b is not a
    assert b.url == "http://other.test:9090"
    a.close()
    b.close()


def test_open_and_new_without_a_client_use_the_default(
    monkeypatch: pytest.MonkeyPatch, tmp_path
) -> None:
    def handler(request: httpx.Request) -> httpx.Response:
        return httpx.Response(201, json={"id": "n1", "version": 1, "data": {}})

    shared = unbbayes.Client("http://test", transport=httpx.MockTransport(handler))
    monkeypatch.setattr(network_module, "default_client", lambda: shared)
    net_file = tmp_path / "one.net"
    net_file.write_text("net {}\n")

    assert unbbayes.new("Rain").client is shared
    assert unbbayes.open(net_file).client is shared
    shared.close()


def test_closing_at_exit_closes_every_client_the_package_made(fresh_defaults: None) -> None:
    by_default = client_module.default_client()
    s = server.Server("http://example.test:8080")
    by_server = s.client()
    mine = unbbayes.Client("http://example.test:8080")  # the caller's own: not the package's

    client_module._close_managed()

    assert by_default.closed
    assert by_server.closed
    assert not mine.closed
    mine.close()


def test_stopping_a_server_closes_the_clients_it_made() -> None:
    s = server.Server("http://example.test:8080")
    a, b = s.client(), s.client(timeout=5.0)
    s.stop()
    assert a.closed and b.closed
    s.stop()  # twice is still fine


#: The README's first snippet, against a stand-in server on a free port, in a fresh interpreter.
FIRST_SNIPPET = textwrap.dedent(
    """
    import json, os, tempfile, threading
    from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer

    class H(BaseHTTPRequestHandler):
        protocol_version = "HTTP/1.1"  # keep-alive, as the real server: the pool keeps sockets
        def _answer(self):
            length = int(self.headers.get("Content-Length") or 0)
            self.rfile.read(length)
            body = json.dumps({"id": "n1", "version": 1, "data": {}}).encode()
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.send_header("Content-Length", str(len(body)))
            self.end_headers()
            self.wfile.write(body)
        do_GET = do_POST = _answer
        def log_message(self, *args):
            pass

    httpd = ThreadingHTTPServer(("127.0.0.1", 0), H)
    threading.Thread(target=httpd.serve_forever, daemon=True).start()
    os.environ["UNBBAYES_URL"] = f"http://127.0.0.1:{httpd.server_port}"

    import unbbayes
    from unbbayes import server

    path = os.path.join(tempfile.mkdtemp(), "asia.net")
    with open(path, "w") as f:
        f.write("net {}\\n")
    unbbayes.open(path)            # no client: the shared default
    unbbayes.new("Rain")
    with server.start() as s:      # UNBBAYES_URL is set, so nothing is started
        unbbayes.new("Wet", s.client())
    print("done")
    """
)


def test_the_first_snippet_leaves_no_socket_open() -> None:
    run = subprocess.run(  # noqa: S603 - this interpreter, our own script
        [sys.executable, "-X", "dev", "-W", "error::ResourceWarning", "-c", FIRST_SNIPPET],
        capture_output=True,
        text=True,
        timeout=60,
    )
    assert run.returncode == 0, run.stderr
    assert run.stdout.strip() == "done"
    assert "ResourceWarning" not in run.stderr, run.stderr
    assert "unclosed" not in run.stderr, run.stderr
