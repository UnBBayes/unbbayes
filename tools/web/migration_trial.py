#!/usr/bin/env python3
"""Does the web version that is live still work on a database that the next version has migrated? (#3303)

A preview on the live database runs the new version's migrations at once, while the live version goes on serving. This tries
that with Docker, on an empty PostgreSQL that is deleted at the end. It never connects to any other database.

    python3 tools/web/migration_trial.py --live ghcr.io/unbbayes/unbbayes-web:1.1.0 --next ghcr.io/unbbayes/unbbayes-web:1.2.0

--next also takes a server jar, which then runs on the Java of the live image. Sign-in is off in both, as in a first
preview. REST v1 is on in both, because the trial edits over it; the live copy has it off. Docs: docs/developer/web-hosting.md.
"""
import argparse
import json
import os
import subprocess
import sys
import time
import urllib.error
import urllib.request

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
NAME = f"ub-migration-trial-{os.getpid()}"  # its own, so that two trials at once leave each other alone
PASSWORD = "trial"  # of a database that lives for a few minutes, on a network of its own
# what may differ between two answers about the same network: words, caches and the undo of one server's memory
VOLATILE = {"compiled", "compiledNow", "undo", "redo", "notes", "dataNotice", "file", "allTablesSet"}


def sh(*command, stdin=None):
    done = subprocess.run(command, input=stdin, capture_output=True, text=True)
    if done.returncode:
        raise SystemExit(f"{' '.join(command[:4])} ... failed:\n{done.stderr or done.stdout}")
    return done.stdout.strip()


def logs(container, *options):
    """What a container wrote, errors of java itself too, which docker answers on the other stream."""
    return subprocess.run(["docker", "logs", *options, container], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True).stdout


def sql(statement):
    return sh("docker", "exec", "-i", f"{NAME}-db", "psql", "-U", "unbbayes", "-d", "unbbayes", "-v", "ON_ERROR_STOP=1", "-qAt",
              stdin=statement)


def tables():
    """Every row that both versions know, as text: what a migration or a timed job must leave alone."""
    return {t: sql(f"SELECT {columns} FROM {t} ORDER BY 1, 2;").splitlines() for t, columns in {
        "network": "id, created_at, deleted_at, owner_hash",
        "op": "network_id, version, author, client_op_id, base_version, action, args, md5(result), created_at",
        "snapshot": "network_id, version, format, md5(content), created_at"}.items()}


class Server:
    """One version of the web server, in a container on the trial's network."""

    def __init__(self, label, what, port, java_image):
        self.label, self.what, self.port, self.java = label, what, port, java_image
        self.name = f"{NAME}-{label}"

    def start(self):
        env = {"SPRING_PROFILES_ACTIVE": "postgres", "SPRING_DATASOURCE_URL": f"jdbc:postgresql://{NAME}-db:5432/unbbayes",
               "SPRING_DATASOURCE_USERNAME": "unbbayes", "SPRING_DATASOURCE_PASSWORD": PASSWORD, "SERVER_ADDRESS": "0.0.0.0",
               "UNBBAYES_WEB_ALLOW_REMOTE": "true", "UNBBAYES_WEB_EXPOSURE_ACK": "container",
               # snapshots after a few edits, so that each version also reads the other's
               "UNBBAYES_WEB_SNAPSHOT_EVERY": "4",
               # so that the next version can copy a gallery model (#1339); a version without it ignores this
               "UNBBAYES_WEB_GALLERY_ENABLED": "true"}
        command = ["docker", "run", "-d", "--name", self.name, "--network", NAME, "-p", f"127.0.0.1:{self.port}:8080"]
        for key, value in env.items():
            command += ["-e", f"{key}={value}"]
        if self.what.endswith(".jar"):
            command += ["-v", f"{os.path.abspath(self.what)}:/server.jar:ro", "--entrypoint", "java", self.java, "-jar", "/server.jar"]
        else:
            command.append(self.what)
        sh(*command)
        for _ in range(120):
            try:
                self.call("GET", "/actuator/health/readiness")
                return self
            except (OSError, AssertionError):  # not listening yet, or 503 while it starts
                if sh("docker", "inspect", "-f", "{{.State.Running}}", self.name) != "true":
                    break
                time.sleep(1)
        raise SystemExit(f"{self.label} did not start:\n" + logs(self.name, "--tail", "40"))

    def stop(self):
        sh("docker", "stop", "-t", "20", self.name)
        self.log = logs(self.name)
        sh("docker", "rm", self.name)

    def call(self, method, path, body=None, headers=None, raw=None):
        headers = dict(headers or {})
        data = raw
        if body is not None:
            data = json.dumps(body).encode()
            headers["Content-Type"] = "application/json"
        request = urllib.request.Request(f"http://127.0.0.1:{self.port}{path}", data=data, method=method, headers=headers)
        try:
            with urllib.request.urlopen(request, timeout=30) as answer:
                text = answer.read().decode()
        except urllib.error.HTTPError as e:
            raise AssertionError(f"{self.label}: {method} {path}: {e.code} {e.read().decode()[:300]}") from None
        return json.loads(text) if text.startswith(("{", "[")) else text

    def import_net(self, path):
        with open(path, "rb") as file:
            content = file.read()
        edge = "trial-boundary"
        raw = (f'--{edge}\r\nContent-Disposition: form-data; name="file"; filename="{os.path.basename(path)}"\r\n\r\n').encode() \
            + content + f"\r\n--{edge}--\r\n".encode()
        made = self.call("POST", "/api/networks/import", raw=raw, headers={"Content-Type": f"multipart/form-data; boundary={edge}"})
        return made["id"], made["ownerToken"]

    def new(self, name):
        made = self.call("POST", "/api/networks", {"name": name})
        return made["id"], made["ownerToken"]

    def act(self, network, action, **args):
        return self.call("POST", f"/api/v1/networks/{network}/actions/{action}", args)

    def node(self, network, name, x):
        """Adds a node with its place, as the editor does. Without one the core chooses it anew at each replay, and versions differ."""
        self.act(network, "add_node", name=name, states=["yes", "no"], x=x, y=300)

    def gallery_copy(self, ref):
        """A copy of a gallery model, with its starting evidence (#1339); None from a version that has no gallery."""
        if not isinstance(self.call("GET", "/api/gallery"), list):
            return None
        return self.call("POST", "/api/networks", {"from": ref})["id"]

    def build(self, network, prefix, count):
        """A chain of nodes: one op for each node and arc, enough of them for a snapshot."""
        for i in range(count):
            self.node(network, f"{prefix}{i}", 40 + 200 * i)
            if i:
                self.act(network, "add_edge", **{"from": f"{prefix}{i - 1}", "to": f"{prefix}{i}"})

    def read(self, network):
        """What a person sees of a network: its nodes, arcs and evidence, and the beliefs."""
        seen = self.call("GET", f"/api/networks/{network}")
        nodes = [n["name"] for n in seen["data"]["nodes"]]
        beliefs = self.call("POST", f"/api/networks/{network}/query", {"targets": nodes})["data"]["posteriors"] if nodes else []
        data = {k: v for k, v in seen["data"].items() if k not in VOLATILE}
        return {"version": seen["version"], "data": data, "beliefs": beliefs}


def check(what, ok, detail=""):
    print(("ok    " if ok else "WRONG ") + what + (f": {detail}" if detail and not ok else ""), flush=True)
    check.wrong += not ok


check.wrong = 0


def differences(was, now, path=""):
    """Where two answers differ, as readable lines."""
    if isinstance(was, dict) and isinstance(now, dict):
        return [d for k in sorted({*was, *now}, key=str) for d in differences(was.get(k), now.get(k), f"{path}/{k}")]
    if isinstance(was, list) and isinstance(now, list) and len(was) == len(now):
        return [d for i, (a, b) in enumerate(zip(was, now)) for d in differences(a, b, f"{path}/{i}")]
    return [] if was == now else [f"{path}: {json.dumps(was)[:160]} -> {json.dumps(now)[:160]}"]


def same(what, was, now):
    found = differences(was, now)
    check(what, not found, "\n        " + "\n        ".join(found[:12]) + f"\n        ({len(found)} in all)")


def lost(before, after):
    return {t: [r for r in rows if r not in set(after[t])][:3] for t, rows in before.items() if not set(rows) <= set(after[t])}


def trial(live, following, wait):
    asia = os.path.join(REPO, "examples", "bn", "net", "asia.net")
    live.start()
    print(f"      live: {live.call('GET', '/api/info')['version']}, schema " + sql("SELECT max(version::int) FROM flyway_schema_history;"))
    clinic, _ = live.import_net(asia)
    live.act(clinic, "set_evidence", evidence={"X": "yes"})
    chain, _ = live.new("Chain")
    live.build(chain, "N", 4)
    deleted, deleted_token = live.new("Deleted lately")
    live.node(deleted, "A", 150)
    live.call("DELETE", f"/api/networks/{deleted}", headers={"X-Owner-Token": deleted_token})
    # deleted 6 days ago: still to be restored for a day, so no timed job may remove it
    sql(f"UPDATE network SET deleted_at = now() - interval '6 days' WHERE id = '{deleted}';")
    before, seen = tables(), {n: live.read(n) for n in (clinic, chain)}
    check("the live version made networks, with a snapshot and a deleted one", len(before["network"]) == 3 and before["snapshot"] != [])

    following.start()
    print(f"      next: {following.call('GET', '/api/info')['version']}, schema " + sql("SELECT max(version::int) FROM flyway_schema_history;"))
    print(f"      both run for {wait} s, so that the timed jobs have their turn", flush=True)
    time.sleep(wait)
    after = tables()
    check("the migrations and the timed jobs changed and removed no row", before == after, str(lost(before, after)))

    # the live version was running all the time; it goes on
    live.act(clinic, "set_evidence", evidence={"X": "yes", "S": "yes"})
    during, _ = live.new("Made during the preview")
    live.build(during, "D", 4)
    check("the live version, still running, edits and makes networks", live.read(during)["version"] > 4)
    live.call("POST", f"/api/networks/{deleted}/restore", headers={"X-Owner-Token": deleted_token})
    check("the live version restores a deleted network", len(live.read(deleted)["data"]["nodes"]) == 1)
    seen = {n: live.read(n) for n in (clinic, chain, during, deleted)}

    # it also starts again on the new schema, as it does after each idle time
    live.stop()
    live.start()
    check("the live version starts again on the new schema", True)
    same("  and shows every network as before", seen, {n: live.read(n) for n in seen})
    live.node(chain, "After", 200)
    late, late_token = live.new("Made after the restart")
    live.build(late, "L", 4)
    live.call("DELETE", f"/api/networks/{late}", headers={"X-Owner-Token": late_token})
    live.call("POST", f"/api/networks/{late}/restore", headers={"X-Owner-Token": late_token})
    check("  and edits, makes, deletes and restores networks", len(live.read(chain)["data"]["nodes"]) == 5)
    seen = {n: live.read(n) for n in (clinic, chain, during, deleted, late)}

    # the traffic moves to the next version
    live.stop()
    following.stop()
    following.start()
    same("the next version opens all of them, with the same beliefs", seen, {n: following.read(n) for n in seen})
    following.node(chain, "FromNext", 250)
    newest, _ = following.new("Made by the next version")
    following.build(newest, "Z", 4)
    copy, _ = following.import_net(asia)
    following.act(copy, "set_evidence", evidence={"D": "yes"})
    check("  and edits and makes networks", len(following.read(newest)["data"]["nodes"]) == 4)
    model = following.gallery_copy("base-rate@1")
    if model:
        check("  and copies a gallery model", following.read(model)["version"] == 1)
    seen = {n: following.read(n) for n in (*seen, newest, copy, *([model] if model else []))}

    # and back: the live version again, with what the next one wrote
    following.stop()
    live.start()
    back = {n: live.read(n) for n in seen}
    if model:
        # a copy takes the model's name by a rename in its first op, which a version before the gallery doesn't replay
        print(f"      the copy's name: {seen[model]['data']['name']!r} in the next version, {back[model]['data']['name']!r} in the live one")
        for answers in (seen, back):
            answers[model]["data"].pop("name")
    same("after rolling back, the live version opens all of them, with the same beliefs", seen, back)
    if model:
        seen.pop(model)
    live.node(newest, "Back", 300)
    check("  and edits a network that the next version made", len(live.read(newest)["data"]["nodes"]) == 5)

    # its timed job, now alone, removes for good what was deleted more than 7 days ago; nothing in the new schema may stop that
    sql(f"UPDATE network SET deleted_at = now() - interval '8 days' WHERE id = '{copy}';")
    before = {t: [r for r in rows if copy not in r] for t, rows in tables().items()}
    end = time.monotonic() + wait
    while sql(f"SELECT count(*) FROM network WHERE id = '{copy}';") != "0" and time.monotonic() < end:
        time.sleep(2)
    after = tables()
    check("  and removes a network of the next version that was deleted 8 days ago, and nothing else", before == after, str(lost(before, after)))
    live.stop()
    for server in (live, following):
        errors = [line for line in server.log.splitlines() if " ERROR " in line]
        check(f"no error in the last log of {server.label}", not errors, "\n".join(errors[:3]))


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--live", required=True, help="the image of the version that is live")
    parser.add_argument("--next", required=True, help="the image, or the jar, of the version to come")
    parser.add_argument("--wait", type=int, default=75, help="seconds for the timed jobs: they first run after 60 (default 75)")
    parser.add_argument("--port", type=int, default=18120, help="the first of two free local ports (default 18120)")
    options = parser.parse_args()
    if options.next.endswith(".jar") and not os.path.isfile(options.next):
        parser.error(f"there is no file {options.next}")  # docker would make an empty folder there

    def clean():
        for part in ("live", "next", "db"):
            subprocess.run(["docker", "rm", "-f", "-v", f"{NAME}-{part}"], capture_output=True)
        subprocess.run(["docker", "network", "rm", NAME], capture_output=True)

    try:
        sh("docker", "network", "create", NAME)
        sh("docker", "run", "-d", "--name", f"{NAME}-db", "--network", NAME, "-e", "POSTGRES_USER=unbbayes", "-e", "POSTGRES_DB=unbbayes",
           "-e", f"POSTGRES_PASSWORD={PASSWORD}", "postgres:17-alpine")
        for _ in range(60):  # over TCP: the image's first, temporary server listens on the socket only
            if subprocess.run(["docker", "exec", f"{NAME}-db", "pg_isready", "-h", "127.0.0.1", "-U", "unbbayes"], capture_output=True).returncode == 0:
                break
            time.sleep(1)
        trial(Server("live", options.live, options.port, options.live), Server("next", options.next, options.port + 1, options.live), options.wait)
    finally:
        clean()
    print("The trial found something wrong." if check.wrong else "The live version works on the new schema, and so does going back.")
    return 1 if check.wrong else 0


if __name__ == "__main__":
    sys.exit(main())
