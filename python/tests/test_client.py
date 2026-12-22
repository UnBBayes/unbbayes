"""The client against a fake server (httpx.MockTransport): requests, retries, errors (#1320)."""

from __future__ import annotations

import json

import httpx
import pytest

import unbbayes
from unbbayes import Beliefs, Client, Network, UnBBayesError


def fake(handler):
    """A client whose requests go to ``handler`` and whose retries do not wait."""
    waits: list[float] = []
    client = Client("http://test", transport=httpx.MockTransport(handler), sleep=waits.append)
    client.waits = waits  # type: ignore[attr-defined]
    return client


VIEW = {"id": "n1", "version": 3, "data": {}, "ownerToken": "owner-secret"}


def test_an_action_posts_its_args_with_an_idempotency_key():
    seen = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request)
        return httpx.Response(200, json={**VIEW, "version": 4, "data": {"ok": True}})

    net = Network(fake(handler), VIEW)
    assert net.do("add_node", name="Rain", states=["yes", "no"]) == {"ok": True}
    request = seen[0]
    assert request.method == "POST"
    assert request.url.path == "/api/v1/networks/n1/actions/add_node"
    assert json.loads(request.content) == {"name": "Rain", "states": ["yes", "no"]}
    assert len(request.headers["Idempotency-Key"]) == 36
    assert net.version == 4


def test_a_retry_after_429_or_503_reuses_the_same_key_so_the_edit_applies_once():
    keys, answers = (
        [],
        iter(
            [
                httpx.Response(
                    503, headers={"Retry-After": "1"}, json={"code": "busy", "message": "busy"}
                ),
                httpx.Response(
                    429,
                    headers={"Retry-After": "2"},
                    json={"code": "rate_limited", "message": "slow"},
                ),
                httpx.Response(200, json=VIEW),
            ]
        ),
    )

    def handler(request: httpx.Request) -> httpx.Response:
        keys.append(request.headers["Idempotency-Key"])
        return next(answers)

    client = fake(handler)
    client.run("n1", "add_node", {"name": "A"})
    assert len(keys) == 3 and len(set(keys)) == 1
    assert client.waits == [1.0, 2.0]


def test_a_server_error_keeps_the_rest_v1_code_message_hint_and_details():
    def handler(request: httpx.Request) -> httpx.Response:
        return httpx.Response(
            412,
            json={
                "code": "stale_version",
                "message": "the network is at version 5",
                "hint": "Read it again.",
                "action": "add_node",
                "details": {"version": 5},
            },
        )

    with pytest.raises(UnBBayesError) as raised:
        fake(handler).run("n1", "add_node", {"name": "A"}, if_match=3)
    error = raised.value
    assert (error.code, error.status, error.action, error.details) == (
        "stale_version",
        412,
        "add_node",
        {"version": 5},
    )
    assert error.hint == "Read it again."


def test_retries_stop_after_the_limit():
    def handler(request: httpx.Request) -> httpx.Response:
        return httpx.Response(503, json={"code": "busy", "message": "busy"})

    client = fake(handler)
    with pytest.raises(UnBBayesError) as raised:
        client.run("n1", "query")
    assert raised.value.code == "busy" and len(client.waits) == client.retries


def failing_then_ok(error: httpx.TransportError, answer: dict):
    """A handler that raises ``error`` once, then answers ``answer``; it counts the calls."""
    calls: list[httpx.Request] = []

    def handler(request: httpx.Request) -> httpx.Response:
        calls.append(request)
        if len(calls) == 1:
            raise error
        return httpx.Response(200, json=answer)

    return handler, calls


def test_a_create_that_timed_out_while_reading_is_not_sent_again():
    # The server may have created the network already; create sends no Idempotency-Key, so a
    # retry could leave a second network (Python review of #1950).
    handler, calls = failing_then_ok(httpx.ReadTimeout("slow"), VIEW)
    with pytest.raises(UnBBayesError) as raised:
        fake(handler).create("Rain")
    assert raised.value.code == "connection_failed"
    assert len(calls) == 1


def test_an_import_that_timed_out_while_reading_is_not_sent_again(tmp_path):
    path = tmp_path / "rain.net"
    path.write_text("net { }")
    handler, calls = failing_then_ok(httpx.ReadTimeout("slow"), VIEW)
    with pytest.raises(UnBBayesError):
        fake(handler).import_file(path)
    assert len(calls) == 1


def test_a_create_that_never_reached_the_server_is_sent_again():
    for error in (
        httpx.ConnectError("refused"),
        httpx.ConnectTimeout("no answer"),
        httpx.PoolTimeout("busy pool"),
    ):
        handler, calls = failing_then_ok(error, VIEW)
        assert fake(handler).create("Rain")["id"] == "n1", error
        assert len(calls) == 2


def test_an_action_that_timed_out_is_sent_again_with_the_same_key():
    handler, calls = failing_then_ok(httpx.ReadTimeout("slow"), {**VIEW, "version": 4})
    fake(handler).run("n1", "add_node", {"name": "Rain"})
    assert len(calls) == 2
    assert calls[0].headers["Idempotency-Key"] == calls[1].headers["Idempotency-Key"]


def test_a_read_that_timed_out_is_sent_again():
    handler, calls = failing_then_ok(httpx.ReadTimeout("slow"), VIEW)
    assert fake(handler).network("n1")["id"] == "n1"
    assert len(calls) == 2


def test_if_match_takes_a_version_or_an_etag():
    sent = []

    def handler(request: httpx.Request) -> httpx.Response:
        sent.append(request.headers.get("If-Match"))
        return httpx.Response(200, json=VIEW)

    client = fake(handler)
    client.run("n1", "add_node", {"name": "A"}, if_match=7)
    client.run("n1", "add_node", {"name": "A"}, if_match='"7.3fa9c1d2"')
    client.run("n1", "add_node", {"name": "A"}, if_match="*")
    assert sent == ['"7"', '"7.3fa9c1d2"', "*"]


def test_a_token_is_sent_as_bearer_and_never_shown(monkeypatch):
    monkeypatch.setenv("UNBBAYES_TOKEN", "ubb_pat_secret")
    seen = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request.headers.get("Authorization"))
        return httpx.Response(200, json=[])

    client = Client("http://test", transport=httpx.MockTransport(handler))
    client.actions()
    assert seen == ["Bearer ubb_pat_secret"]
    assert "secret" not in repr(client)
    assert "secret" not in repr(Network(client, VIEW))


def test_the_url_comes_from_the_argument_then_unbbayes_url(monkeypatch):
    monkeypatch.setenv("UNBBAYES_URL", "http://env:9/")
    assert Client().url == "http://env:9"
    assert Client("http://arg").url == "http://arg"
    monkeypatch.delenv("UNBBAYES_URL")
    assert Client().url == "http://localhost:8080"


def test_open_uploads_the_file_as_multipart(tmp_path):
    network_file = tmp_path / "tiny.net"
    network_file.write_text("net {}\n")
    seen = []

    def handler(request: httpx.Request) -> httpx.Response:
        seen.append(request)
        return httpx.Response(201, json=VIEW)

    net = unbbayes.open(network_file, client=fake(handler))
    assert net.id == "n1" and net.owner_token == "owner-secret"
    assert seen[0].url.path == "/api/v1/networks/import"
    assert b'filename="tiny.net"' in seen[0].content


def test_query_reads_posteriors_into_beliefs():
    data = {
        "posteriors": [{"node": "L", "states": ["yes", "no"], "probabilities": [0.4887, 0.5113]}],
        "probabilityOfEvidence": 0.11,
    }

    def handler(request: httpx.Request) -> httpx.Response:
        assert json.loads(request.content) == {"targets": ["L"], "evidence": {"S": "yes"}}
        return httpx.Response(200, json={**VIEW, "data": data})

    beliefs = Network(fake(handler), VIEW).query("L", evidence={"S": "yes"})
    assert beliefs == {"L": {"yes": 0.4887, "no": 0.5113}}
    assert beliefs.probability_of_evidence == 0.11
    pandas = pytest.importorskip("pandas")
    frame = beliefs.to_frame()
    assert isinstance(frame, pandas.DataFrame) and list(frame.columns) == [
        "node",
        "state",
        "probability",
    ]


def test_observe_needs_a_finding_and_sends_set_evidence():
    sent = []

    def handler(request: httpx.Request) -> httpx.Response:
        sent.append((request.url.path.rsplit("/", 1)[1], json.loads(request.content)))
        return httpx.Response(200, json=VIEW)

    net = Network(fake(handler), VIEW)
    with pytest.raises(UnBBayesError):
        net.observe()
    net.observe({"X": "yes"}, S={"not": "no"})
    assert sent == [("set_evidence", {"evidence": {"X": "yes", "S": {"not": "no"}}})]


def test_beliefs_is_a_plain_dict():
    assert isinstance(Beliefs(), dict)
