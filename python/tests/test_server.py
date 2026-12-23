"""``unbbayes.server``: finding a running server or starting one (#1320).

These tests need no Java: :func:`unbbayes.server.launch` runs a small Python stand-in that answers
the readiness probe the way the web server does. The real jar is started by
``test_start_runs_the_real_jar`` when ``UNBBAYES_JAR`` names one (the live job in python.yml).
"""

from __future__ import annotations

import os
import sys
from pathlib import Path

import httpx
import pytest

import unbbayes
from unbbayes import UnBBayesError, server

#: A stand-in server: listens on $PORT of 127.0.0.1 and answers readiness with UP after a short
#: delay, so start() has to wait for it.
STAND_IN = """
import json, os, time
from http.server import BaseHTTPRequestHandler, HTTPServer
time.sleep(0.3)
class H(BaseHTTPRequestHandler):
    def do_GET(self):
        body = json.dumps({"status": "UP"}).encode()
        self.send_response(200 if self.path == "/actuator/health/readiness" else 404)
        self.send_header("Content-Type", "application/json")
        self.end_headers()
        self.wfile.write(body)
    def log_message(self, *args):
        pass
HTTPServer(("127.0.0.1", int(os.environ["PORT"])), H).serve_forever()
"""


@pytest.fixture
def no_env(monkeypatch: pytest.MonkeyPatch) -> None:
    """No server named by the environment."""
    for name in ("UNBBAYES_URL", "UNBBAYES_JAR"):
        monkeypatch.delenv(name, raising=False)


def test_a_url_is_used_as_it_is(no_env: None) -> None:
    s = server.start("http://example.test:8080/")
    assert s.url == "http://example.test:8080"
    assert not s.started
    s.stop()  # nothing to stop, and no error


def test_unbbayes_url_names_the_running_server(monkeypatch: pytest.MonkeyPatch) -> None:
    monkeypatch.setenv("UNBBAYES_URL", "http://localhost:9999")
    monkeypatch.setenv("UNBBAYES_JAR", "/nowhere.jar")  # the URL wins: nothing is started
    with server.start() as s:
        assert s.url == "http://localhost:9999"
        assert s.client().url == "http://localhost:9999"


def test_without_a_url_a_jar_or_a_runtime_the_error_says_what_to_set(no_env: None) -> None:
    assert not server.BUNDLED_JAR.exists(), "0.1.0 ships no runtime"
    with pytest.raises(UnBBayesError) as caught:
        server.start()
    assert caught.value.code == "no_server"
    assert "UNBBAYES_URL" in (caught.value.hint or "")
    assert "UNBBAYES_JAR" in (caught.value.hint or "")


def test_a_missing_jar_is_named(no_env: None, tmp_path: Path) -> None:
    with pytest.raises(UnBBayesError) as caught:
        server.start(jar=tmp_path / "missing.jar")
    assert caught.value.code == "no_server"
    assert "missing.jar" in caught.value.message


def test_java_comes_from_java_home(monkeypatch: pytest.MonkeyPatch, tmp_path: Path) -> None:
    java = tmp_path / "bin" / "java"
    java.parent.mkdir()
    java.write_text("")
    monkeypatch.setenv("JAVA_HOME", str(tmp_path))
    assert server._find_java(None) == str(java)
    assert server._find_java("/opt/jdk/bin/java") == "/opt/jdk/bin/java"


def test_no_java_is_a_clear_error(monkeypatch: pytest.MonkeyPatch, tmp_path: Path) -> None:
    monkeypatch.delenv("JAVA_HOME", raising=False)
    monkeypatch.setenv("PATH", str(tmp_path))
    with pytest.raises(UnBBayesError) as caught:
        server._find_java(None)
    assert caught.value.code == "no_java"


def test_launch_waits_for_readiness_then_stops_the_server() -> None:
    s = server.launch([sys.executable, "-c", STAND_IN], timeout=30, poll=0.05)
    try:
        assert s.started
        assert s.url.startswith("http://127.0.0.1:")
        answer = httpx.get(s.url + server.READINESS, timeout=5)
        assert answer.json() == {"status": "UP"}
    finally:
        s.stop()
    assert not s.started
    with pytest.raises(httpx.HTTPError):
        httpx.get(s.url + server.READINESS, timeout=2)
    s.stop()  # a second stop is harmless


def test_a_server_that_exits_reports_its_log() -> None:
    code = "import sys; print('port already in use'); sys.exit(3)"
    with pytest.raises(UnBBayesError) as caught:
        server.launch([sys.executable, "-c", code], timeout=30, poll=0.05)
    error = caught.value
    assert error.code == "server_failed"
    assert "status 3" in error.message
    assert "port already in use" in error.details["log_tail"]


def test_a_server_that_never_gets_ready_times_out_and_is_stopped() -> None:
    code = "import time; time.sleep(60)"
    with pytest.raises(UnBBayesError) as caught:
        server.launch([sys.executable, "-c", code], timeout=0.5, poll=0.05, probe=lambda url: False)
    assert caught.value.code == "server_failed"
    assert "not ready after 0.5 s" in caught.value.message


@pytest.mark.skipif(not os.environ.get("UNBBAYES_JAR"), reason="UNBBAYES_JAR is not set")
def test_start_runs_the_real_jar(monkeypatch: pytest.MonkeyPatch) -> None:
    """The web server's jar, started by the package: Asia's anchor (X = yes) through it."""
    monkeypatch.delenv("UNBBAYES_URL", raising=False)
    asia = Path(__file__).resolve().parents[2] / "examples" / "bn" / "net" / "asia.net"
    with server.start() as s:
        assert s.started
        net = unbbayes.open(asia, s.client())
        try:
            beliefs = net.observe(X="yes").query(["L"])
            assert beliefs["L"]["yes"] == pytest.approx(0.4887, abs=1e-4)
        finally:
            net.delete()
