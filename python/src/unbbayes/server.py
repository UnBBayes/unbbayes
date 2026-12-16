"""Finding or starting an UnBBayes web server for the client (#1320).

:func:`start` returns a :class:`Server` whose ``url`` the client can use. It looks, in order, for:

1. ``url``, or the ``UNBBAYES_URL`` environment variable: a server that is already running. Nothing
   is started, and :meth:`Server.stop` does nothing.
2. ``jar``, or the ``UNBBAYES_JAR`` environment variable: the web server's jar
   (``unbbayes-web-server-*.jar``). It is started with Java 21 or later on a free port of
   ``127.0.0.1``, with the server's defaults: networks in memory and no login (``auth.mode=off``).
3. A runtime bundled in the package (``unbbayes/_runtime/unbbayes-web-server.jar``). Version 0.1.0
   ships without one, so :func:`start` then raises :class:`~unbbayes.errors.UnBBayesError` with
   ``code="no_server"`` and a hint naming the two variables.

>>> with unbbayes.server.start() as server:            # doctest: +SKIP
...     net = unbbayes.open("asia.net", server.client())

A started server is stopped by :meth:`Server.stop`, by leaving the ``with`` block, or when Python
exits. Its output goes to a log file whose last lines are in the error if it fails to start.
"""

from __future__ import annotations

import atexit
import contextlib
import os
import shutil
import socket
import subprocess
import tempfile
import time
from collections.abc import Callable, Sequence
from pathlib import Path
from types import TracebackType

import httpx

from .client import Client, manage
from .errors import UnBBayesError

#: Where a wheel that bundles the server keeps its jar (none in 0.1.0).
BUNDLED_JAR = Path(__file__).parent / "_runtime" / "unbbayes-web-server.jar"

#: The server's readiness probe; it answers ``{"status":"UP"}`` once the server takes requests.
READINESS = "/actuator/health/readiness"

#: How many lines of the server's log an error quotes.
LOG_TAIL_LINES = 20


class Server:
    """A server the client can talk to; the process too, when :func:`start` launched it.

    Attributes:
        url: the server's base URL, e.g. ``http://127.0.0.1:52817``.
        log: the started server's log file, or ``None`` for a server that was already running.
    """

    def __init__(
        self,
        url: str,
        process: subprocess.Popen[bytes] | None = None,
        log: Path | None = None,
    ) -> None:
        self.url = url.rstrip("/")
        self.log = log
        self._process = process
        self._clients: list[Client] = []

    @property
    def started(self) -> bool:
        """Whether :func:`start` launched this server (and :meth:`stop` will end it)."""
        return self._process is not None

    def client(self, **kwargs: object) -> Client:
        """A :class:`~unbbayes.client.Client` for this server; ``kwargs`` go to its constructor.

        The server owns it: :meth:`stop` (the end of a ``with`` block) closes it, and so does the
        interpreter's exit, so no socket is left open (#2102).
        """
        client = manage(Client(self.url, **kwargs))  # type: ignore[arg-type]
        self._clients.append(client)
        return client

    def stop(self, timeout: float = 10.0) -> None:
        """Closes the clients :meth:`client` made, then ends a started server: politely first, then
        by force. Safe to call twice."""
        clients, self._clients = self._clients, []
        for client in clients:
            client.close()
        process, self._process = self._process, None
        if process is None or process.poll() is not None:
            return
        process.terminate()
        try:
            process.wait(timeout)
        except subprocess.TimeoutExpired:
            process.kill()
            process.wait(timeout)

    def __enter__(self) -> Server:
        return self

    def __exit__(
        self,
        exc_type: type[BaseException] | None,
        exc: BaseException | None,
        tb: TracebackType | None,
    ) -> None:
        self.stop()

    def __repr__(self) -> str:
        return f"Server({self.url!r}, started={self.started})"


def start(
    url: str | None = None,
    *,
    jar: str | Path | None = None,
    java: str | None = None,
    port: int | None = None,
    timeout: float = 120.0,
) -> Server:
    """Returns a running server: the one at ``url``, or one started from a jar.

    Args:
        url: a running server; defaults to ``UNBBAYES_URL``. When set, nothing is started.
        jar: the web server's jar; defaults to ``UNBBAYES_JAR``, then to a bundled runtime.
        java: the ``java`` program; defaults to ``$JAVA_HOME/bin/java``, then ``java`` on the PATH.
        port: the port to listen on, on ``127.0.0.1``; defaults to a free one.
        timeout: seconds to wait for the server to be ready.

    Raises:
        UnBBayesError: ``no_server`` when there is no URL, jar or runtime, ``no_java`` when Java is
            missing, ``server_failed`` when the server exits or is not ready within ``timeout``.
    """
    url = url or os.environ.get("UNBBAYES_URL")
    if url:
        return Server(url)
    jar_path = _find_jar(jar)
    command = [_find_java(java), "-jar", str(jar_path)]
    return launch(command, port=port, timeout=timeout)


def launch(
    command: Sequence[str],
    *,
    port: int | None = None,
    timeout: float = 120.0,
    poll: float = 0.25,
    probe: Callable[[str], bool] | None = None,
) -> Server:
    """Runs ``command`` as a server on ``port`` and waits until its readiness probe says UP.

    The port reaches the server as the ``PORT`` environment variable (the web server's
    ``server.port=${PORT:8080}``) and the server listens on ``127.0.0.1`` only. :func:`start` builds
    the ``java -jar`` command; tests pass a stand-in.
    """
    port = port or _free_port()
    url = f"http://127.0.0.1:{port}"
    probe = probe or _ready
    log_fd, log_name = tempfile.mkstemp(prefix="unbbayes-server-", suffix=".log")
    log = Path(log_name)
    env = {**os.environ, "PORT": str(port)}
    with os.fdopen(log_fd, "wb") as out:
        process = subprocess.Popen(  # noqa: S603 - the command is the caller's java and jar
            list(command), stdout=out, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL, env=env
        )
    server = Server(url, process, log)
    atexit.register(server.stop)
    deadline = time.monotonic() + timeout
    while True:
        code = process.poll()
        if code is not None:
            server.stop()
            raise _failed(f"the server exited with status {code} before it was ready", log)
        if probe(url):
            return server
        if time.monotonic() >= deadline:
            server.stop()
            raise _failed(f"the server was not ready after {timeout:g} s", log)
        time.sleep(poll)


def _find_jar(jar: str | Path | None) -> Path:
    """The jar to run: the argument, ``UNBBAYES_JAR`` or the bundled runtime."""
    named = jar or os.environ.get("UNBBAYES_JAR")
    if named:
        path = Path(named).expanduser()
        if not path.is_file():
            raise UnBBayesError(
                "no_server",
                f"the server jar {str(path)!r} does not exist",
                hint="build it with `mvn -Pclient package -f web/server/pom.xml`",
            )
        return path
    if BUNDLED_JAR.is_file():
        return BUNDLED_JAR
    raise UnBBayesError(
        "no_server",
        "no UnBBayes server to use: this package has no bundled runtime",
        hint="set UNBBAYES_URL to a running server, or UNBBAYES_JAR to the web server's jar",
    )


def _find_java(java: str | None) -> str:
    """The ``java`` program: the argument, ``$JAVA_HOME/bin/java`` or ``java`` on the PATH."""
    if java:
        return java
    home = os.environ.get("JAVA_HOME")
    if home:
        for name in ("java", "java.exe"):
            candidate = Path(home) / "bin" / name
            if candidate.is_file():
                return str(candidate)
    found = shutil.which("java")
    if found:
        return found
    raise UnBBayesError(
        "no_java",
        "Java was not found (the server needs Java 21 or later)",
        hint="install a JDK, e.g. Temurin 21, or set JAVA_HOME",
    )


def _free_port() -> int:
    """A port no one listens on right now (the OS picks it)."""
    with socket.socket(socket.AF_INET, socket.SOCK_STREAM) as s:
        s.bind(("127.0.0.1", 0))
        return int(s.getsockname()[1])


def _ready(url: str) -> bool:
    """Whether the readiness probe answers UP; any error means "not yet"."""
    with contextlib.suppress(httpx.HTTPError, ValueError):
        answer = httpx.get(url + READINESS, timeout=2.0)
        return answer.status_code == 200 and answer.json().get("status") == "UP"
    return False


def _failed(message: str, log: Path) -> UnBBayesError:
    """A ``server_failed`` error quoting the last lines of the server's log."""
    try:
        lines = log.read_text(errors="replace").splitlines()[-LOG_TAIL_LINES:]
    except OSError:
        lines = []
    return UnBBayesError(
        "server_failed",
        message,
        hint=f"the server's log is {log}",
        details={"log_tail": lines},
    )
