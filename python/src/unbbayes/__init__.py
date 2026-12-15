"""UnBBayes for Python: a thin client over the UnBBayes web server's REST API v1.

>>> import unbbayes                                       # doctest: +SKIP
>>> net = unbbayes.open("asia.net")                       # uploads the file to the server
>>> net.observe(X="yes").query(["L", "T"])                # beliefs, as {node: {state: p}}

The server is ``UNBBAYES_URL`` (default ``http://localhost:8080``); a token, when the server needs
one, comes from ``UNBBAYES_TOKEN``. :func:`unbbayes.server.start` finds that server or starts
one from the web server's jar (``UNBBAYES_JAR``). Names mirror the MCP tools and the REST v1
actions, and :meth:`Network.do` runs any action by name. Every number comes from the server's
engine.
"""

from __future__ import annotations

from pathlib import Path

from . import server
from .client import Client
from .errors import UnBBayesError
from .network import Beliefs, Network

__all__ = ["Beliefs", "Client", "Network", "UnBBayesError", "__version__", "new", "open", "server"]

#: The package version, kept in step with ``pyproject.toml`` (checked by the tests).
__version__ = "0.1.0.dev0"


def open(path: str | Path, client: Client | None = None) -> Network:  # noqa: A001 - the API's name
    """Uploads a ``.net``, ``.dne`` or XMLBIF file and returns a :class:`Network`."""
    return Network.open(path, client)


def new(name: str | None = None, client: Client | None = None) -> Network:
    """Creates an empty network on the server."""
    return Network.new(name, client)
