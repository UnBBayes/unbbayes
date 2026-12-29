"""A network on the server, with methods named after the MCP tools and REST v1 actions.

>>> net = unbbayes.open("examples/bn/net/asia.net")   # doctest: +SKIP
>>> net.observe(X="yes")                               # doctest: +SKIP
>>> net.query(["L", "T"])                              # doctest: +SKIP
{'L': {'yes': 0.4887..., 'no': ...}, 'T': {...}}

Every method is one REST call, so what the client does is exactly what the server's action layer
does: no second implementation of inference or validation lives here. :meth:`Network.do` runs any
action by name, for the ones without a method of their own.
"""

from __future__ import annotations

from collections.abc import Mapping, Sequence
from pathlib import Path
from typing import Any

from .client import Client, default_client
from .errors import UnBBayesError


class Beliefs(dict[str, dict[str, float]]):
    """``query``'s posteriors, as ``{node: {state: probability}}``, plus P(evidence).

    A plain ``dict``, so it prints, compares and serialises as one; :meth:`to_frame` gives a pandas
    ``DataFrame`` (one row per node and state) when pandas is installed
    (``pip install unbbayes[pandas]``).
    """

    probability_of_evidence: float | None = None

    @classmethod
    def from_query(cls, data: Mapping[str, Any]) -> Beliefs:
        """Reads ``query``'s data: ``{posteriors: [{node, states, probabilities}], ...}``."""
        beliefs = cls()
        for posterior in data.get("posteriors", []):
            beliefs[posterior["node"]] = dict(
                zip(posterior["states"], posterior["probabilities"], strict=True)
            )
        beliefs.probability_of_evidence = data.get("probabilityOfEvidence")
        return beliefs

    def to_frame(self) -> Any:
        """A ``DataFrame`` with columns ``node``, ``state`` and ``probability``."""
        try:
            import pandas as pd
        except ImportError as e:  # pragma: no cover - depends on the environment
            raise ImportError("to_frame needs pandas: pip install 'unbbayes[pandas]'") from e
        rows = [(node, state, p) for node, states in self.items() for state, p in states.items()]
        return pd.DataFrame(rows, columns=["node", "state", "probability"])


class Network:
    """One network on the server. Make one with :func:`unbbayes.open` or :func:`unbbayes.new`.

    Attributes:
        id: the server's id for it.
        version: the version after the last call this object made; edits made elsewhere move it on.
        owner_token: the token that lets this client delete or restore the network (#1283), when the
            server issued one on creation. Never printed.
    """

    def __init__(self, client: Client, view: Mapping[str, Any]) -> None:
        self.client = client
        self.id: str = view["id"]
        self.version: int = view.get("version", 0)
        self.owner_token: str | None = view.get("ownerToken")
        self._data: Mapping[str, Any] = view.get("data") or {}

    def __repr__(self) -> str:
        return f"Network({self.id!r}, version={self.version})"

    # --- making one -----------------------------------------------------------------------------

    @classmethod
    def open(cls, path: str | Path, client: Client | None = None) -> Network:
        """Uploads a ``.net``, ``.dne`` or XMLBIF file to the server and returns the new network.

        With no ``client``, the shared :func:`~unbbayes.client.default_client` is used.
        """
        client = client or default_client()
        return cls(client, client.import_file(path))

    @classmethod
    def new(cls, name: str | None = None, client: Client | None = None) -> Network:
        """Creates an empty network on the server (with no ``client``, the shared default)."""
        client = client or default_client()
        return cls(client, client.create(name))

    @classmethod
    def attach(cls, network_id: str, client: Client | None = None) -> Network:
        """Wraps a network that already exists on the server, by id (default client as in open)."""
        client = client or default_client()
        return cls(client, client.network(network_id))

    # --- any action -----------------------------------------------------------------------------

    def do(
        self,
        action: str,
        args: Mapping[str, Any] | None = None,
        *,
        if_match: int | str | None = None,
        **kwargs: Any,
    ) -> Any:
        """Runs any action by name and returns its ``data``; arguments in ``args`` or as keywords.

        ``if_match=self.version`` refuses the call with ``stale_version`` if someone else edited the
        network since this object last saw it.
        """
        merged = {**(args or {}), **kwargs}
        answer = self.client.run(self.id, action, merged, if_match=if_match)
        self.version = answer.get("version", self.version)
        return answer.get("data")

    def batch(
        self, actions: Sequence[Mapping[str, Any]], *, if_match: int | str | None = None
    ) -> Any:
        """Runs ``[{"action", "args"}, ...]`` as one call, all or nothing (at most 200)."""
        answer = self.client.batch(self.id, list(actions), if_match=if_match)
        self.version = answer.get("version", self.version)
        return answer.get("data")

    # --- building -------------------------------------------------------------------------------

    def add_node(self, name: str, states: Sequence[str] | None = None, **kwargs: Any) -> Network:
        """Adds a node: a chance node by default, or ``kind="decision"`` / ``"utility"``."""
        args: dict[str, Any] = {"name": name, **kwargs}
        if states is not None:
            args["states"] = list(states)
        self.do("add_node", args)
        return self

    def add_edge(self, parent: str, child: str) -> Network:
        """Adds an arc from ``parent`` (the cause) to ``child`` (the effect)."""
        self.do("add_edge", {"from": parent, "to": child})
        return self

    def set_cpt(
        self, node: str, probabilities: Sequence[Any] | None = None, **kwargs: Any
    ) -> Network:
        """Sets a node's table: ``probabilities`` (one list per parent row, or flat) or ``rows``."""
        args: dict[str, Any] = {"node": node, **kwargs}
        if probabilities is not None:
            args["probabilities"] = list(probabilities)
        self.do("set_cpt", args)
        return self

    def describe(self) -> Any:
        """The network's nodes, states, arcs and tables (the ``describe_network`` action)."""
        return self.do("describe_network")

    # --- inference ------------------------------------------------------------------------------

    def observe(self, evidence: Mapping[str, Any] | None = None, **findings: Any) -> Network:
        """Enters evidence, merged by node with earlier evidence (``set_evidence``).

        A finding is a state (``X="yes"``), ``{"not": "yes"}`` or ``{"likelihood": [0.8, 0.2]}``.
        """
        merged = {**(evidence or {}), **findings}
        if not merged:
            raise UnBBayesError(
                "invalid_arguments",
                "observe needs at least one finding",
                hint="To remove evidence, use clear().",
            )
        self.do("set_evidence", {"evidence": merged})
        return self

    def clear(self, nodes: Sequence[str] | None = None) -> Network:
        """Removes evidence: from ``nodes``, or from every node."""
        self.do("clear_evidence", {"nodes": list(nodes)} if nodes is not None else {})
        return self

    def query(
        self, targets: Sequence[str] | str | None = None, evidence: Mapping[str, Any] | None = None
    ) -> Beliefs:
        """Posteriors of ``targets`` (every chance node when omitted).

        ``evidence`` here is a what-if: it applies to this query only and is not kept.
        """
        args: dict[str, Any] = {}
        if targets is not None:
            args["targets"] = [targets] if isinstance(targets, str) else list(targets)
        if evidence:
            args["evidence"] = dict(evidence)
        return Beliefs.from_query(self.do("query", args))

    def expected_utilities(self) -> dict[str, dict[str, float | None]]:
        """For an influence diagram: ``{decision: {option: expected utility}}``.

        An option under which the evidence is impossible has ``None``. So has every option of a
        decision that can't be calculated yet, because evidence depends on another open decision;
        then ``do("expected_utilities")`` says why, in ``noUtilities``.
        """
        data = self.do("expected_utilities")
        return {
            d["node"]: dict(zip(d["options"], d["expectedUtilities"], strict=True))
            for d in data.get("decisions", [])
        }

    # --- lifecycle ------------------------------------------------------------------------------

    def delete(self) -> None:
        """Deletes the network on the server (it can be restored until the purge)."""
        self.client.delete(self.id, self.owner_token)
