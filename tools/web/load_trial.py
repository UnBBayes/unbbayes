#!/usr/bin/env python3
"""What fits in the public copy: a class that opens one model, and the copies that homework makes (#3892, #1339).

It starts a server of its own, with PostgreSQL, in Docker, with the memory, the processor and the limits of the public copy
(deploy/cloudrun/service.yaml), and deletes both at the end. It has no option for the address of a server, so it never loads a
real one. Sign-in is off: the numbers are about memory, processor and storage, which sign-in hardly changes.

    mvn -B -DskipTests package -f web/server/pom.xml        # or any server jar
    python3 tools/web/load_trial.py --jar web/server/target/unbbayes-web-server-*.jar

Three trials, each on a fresh server:
  class    40 people behind one address open the same model at once: each gets a copy and opens its editor
  copies   the storage one copy takes, after some edits, for models of several sizes
  editors  open editors, each on a copy of its own, until the server says no or runs out of memory

Docs: docs/developer/web-limits.md, "What fits on the public copy".
"""
import argparse
import base64
import http.client
import json
import os
import random
import socket
import struct
import subprocess
import tempfile
import threading
import time
import uuid

REPO = os.path.dirname(os.path.dirname(os.path.dirname(os.path.abspath(__file__))))
NAME = f"ub-load-trial-{os.getpid()}"  # its own, so that two trials at once leave each other alone
PASSWORD = "trial"  # of a database that lives for a few minutes, on a network of its own
MODELS = {"asia": "examples/bn/net/asia.net", "child": "examples/gallery/bnlearn/child.net",
          "insurance": "examples/gallery/bnlearn/insurance.net", "hailfinder": "examples/gallery/bnlearn/hailfinder.net"}


def large_model():
    """A network near what a guest may import, to stand for the largest copy: 40 nodes of 8 states, each with the two before it."""
    states = " ".join(f'"s{i}"' for i in range(8))
    text = ["net {}"]
    for n in range(40):
        text.append(f"node N{n} {{ states = ({states}); position = ({100 + 90 * (n % 8)} {100 + 90 * (n // 8)}); }}")
    for n in range(40):
        parents = [f"N{p}" for p in (n - 2, n - 1) if p >= 0]
        rows = " ".join(["0.125"] * 8 * 8 ** len(parents))
        text.append(f"potential (N{n} | {' '.join(parents)}) {{ data = ({rows}); }}")
    path = os.path.join(tempfile.mkdtemp(prefix="load-trial-"), "large.net")
    with open(path, "w") as file:
        file.write("\n".join(text) + "\n")
    return path


def sh(*command, stdin=None):
    done = subprocess.run(command, input=stdin, capture_output=True, text=True)
    if done.returncode:
        raise SystemExit(f"{' '.join(command[:4])} ... failed:\n{done.stderr or done.stdout}")
    return done.stdout.strip()


class Server:
    """The web server and its database, as small as the public copy's."""

    def __init__(self, jar, port, memory, cpus, image):
        self.jar, self.port, self.memory, self.cpus, self.image = os.path.abspath(jar), port, memory, cpus, image
        self.app, self.db = f"{NAME}-app", f"{NAME}-db"
        self.peak = 0.0
        self.sampling = False

    def __enter__(self):
        try:
            self.start()
        except BaseException as error:  # Ctrl-C and a failed command too: __exit__ isn't called when __enter__ fails
            self.__exit__(type(error), error, None)
            raise
        return self

    def start(self):
        sh("docker", "network", "create", NAME)
        sh("docker", "run", "-d", "--name", self.db, "--network", NAME, "-e", "POSTGRES_USER=unbbayes",
           "-e", f"POSTGRES_PASSWORD={PASSWORD}", "-e", "POSTGRES_DB=unbbayes", "postgres:17-alpine")
        self.wait(lambda: subprocess.run(["docker", "exec", self.db, "pg_isready", "-h", "127.0.0.1", "-U", "unbbayes"],
                                         capture_output=True).returncode == 0, "the database")
        env = {"SPRING_PROFILES_ACTIVE": "postgres", "SERVER_ADDRESS": "0.0.0.0",
               "SPRING_DATASOURCE_URL": f"jdbc:postgresql://{self.db}:5432/unbbayes", "SPRING_DATASOURCE_USERNAME": "unbbayes",
               "SPRING_DATASOURCE_PASSWORD": PASSWORD, "JAVA_TOOL_OPTIONS": "-XX:MaxRAMPercentage=55",
               "UNBBAYES_WEB_ALLOW_REMOTE": "true", "UNBBAYES_WEB_TRUST_PROXY": "true",
               "UNBBAYES_WEB_ALLOWED_ORIGINS": f"http://127.0.0.1:{self.port}",
               "UNBBAYES_WEB_LIMITS_NETWORKS": "3000", "UNBBAYES_WEB_LIMITS_STORAGE_BYTES": "400000000"}
        sh("docker", "run", "-d", "--name", self.app, "--network", NAME, "--memory", self.memory, "--memory-swap", self.memory,
           "--cpus", self.cpus, "-p", f"127.0.0.1:{self.port}:8080", "-v", f"{self.jar}:/app.jar:ro",
           *[part for k, v in env.items() for part in ("-e", f"{k}={v}")], self.image, "java", "-jar", "/app.jar")
        self.wait(self.healthy, "the server")
        self.sampling = True
        threading.Thread(target=self.sample, daemon=True).start()

    def __exit__(self, *error):
        self.sampling = False
        if error[0]:  # the server's last lines, when it got as far as having any; never an error of its own
            subprocess.run(["docker", "logs", "--tail", "40", self.app])
        for container in (self.app, self.db):
            subprocess.run(["docker", "rm", "-f", "-v", container], capture_output=True)
        subprocess.run(["docker", "network", "rm", NAME], capture_output=True)

    def wait(self, ready, what, seconds=180):
        end = time.time() + seconds
        while time.time() < end:
            if ready():
                return
            time.sleep(1)
        raise SystemExit(f"{what} didn't start in {seconds} s")

    def healthy(self):
        try:
            return self.call("GET", "/actuator/health/readiness")[0] == 200
        except OSError:
            return False

    def sample(self):
        """The most memory the server's container held, in MiB."""
        while self.sampling:
            self.measure()

    def measure(self):
        done = subprocess.run(["docker", "stats", "--no-stream", "--format", "{{.MemUsage}}", self.app],
                              capture_output=True, text=True)
        used = done.stdout.split("/")[0].strip()
        for unit, factor in (("GiB", 1024), ("MiB", 1), ("KiB", 1 / 1024)):
            if used.endswith(unit):
                self.peak = max(self.peak, float(used[:-len(unit)]) * factor)
                break

    def died(self):
        state = json.loads(sh("docker", "inspect", "--format", "{{json .State}}", self.app))
        log = subprocess.run(["docker", "logs", self.app], stdout=subprocess.PIPE, stderr=subprocess.STDOUT, text=True).stdout
        return state["OOMKilled"] or not state["Running"] or "OutOfMemoryError" in log

    def sql(self, statement):
        return sh("docker", "exec", "-i", self.db, "psql", "-U", "unbbayes", "-d", "unbbayes", "-qAt", stdin=statement)

    def call(self, method, path, body=None, headers=None):
        connection = http.client.HTTPConnection("127.0.0.1", self.port, timeout=120)
        try:
            connection.request(method, path, body, headers or {})
            answer = connection.getresponse()
            return answer.status, answer.read()
        finally:
            connection.close()

    def copy(self, model, address):
        """A new network from a model's file, which is how the page makes a copy of a gallery model: (status, view)."""
        with open(os.path.join(REPO, model) if not os.path.isabs(model) else model, "rb") as file:
            content = file.read()
        boundary = uuid.uuid4().hex
        body = (f"--{boundary}\r\nContent-Disposition: form-data; name=\"file\"; filename=\"{os.path.basename(model)}\"\r\n"
                f"Content-Type: application/octet-stream\r\n\r\n").encode() + content + f"\r\n--{boundary}--\r\n".encode()
        status, answer = self.call("POST", "/api/networks/import", body, {
            "Content-Type": f"multipart/form-data; boundary={boundary}", "X-Forwarded-For": address,
            "Origin": f"http://127.0.0.1:{self.port}"})
        return status, json.loads(answer) if answer else {}


class Editor:
    """An open editor: the WebSocket of one network (RFC 6455, as much of it as this needs)."""

    def __init__(self, server, network, address):
        self.socket = socket.create_connection(("127.0.0.1", server.port), timeout=120)
        key = base64.b64encode(os.urandom(16)).decode()
        self.socket.sendall((f"GET /ws/networks/{network}?since=0&author={uuid.uuid4()} HTTP/1.1\r\n"
                             f"Host: 127.0.0.1:{server.port}\r\nUpgrade: websocket\r\nConnection: Upgrade\r\n"
                             f"Sec-WebSocket-Key: {key}\r\nSec-WebSocket-Version: 13\r\n"
                             f"Origin: http://127.0.0.1:{server.port}\r\nX-Forwarded-For: {address}\r\n\r\n").encode())
        self.stream = self.socket.makefile("rb")
        status = self.stream.readline().decode()
        while self.stream.readline() not in (b"\r\n", b""):
            pass
        if " 101 " not in status:
            raise OSError("no WebSocket: " + status.strip())

    def read(self):
        """The next message, as JSON. A close raises OSError with its code and reason."""
        data = b""
        while True:
            head = self.stream.read(2)
            if len(head) < 2:
                raise OSError("the connection ended")
            opcode, length = head[0] & 15, head[1] & 127
            if length == 126:
                length = struct.unpack(">H", self.stream.read(2))[0]
            elif length == 127:
                length = struct.unpack(">Q", self.stream.read(8))[0]
            payload = self.stream.read(length)
            if opcode == 8:
                raise OSError(f"closed {struct.unpack('>H', payload[:2])[0]} {payload[2:].decode()}" if payload else "closed")
            if opcode == 9:
                self.write(payload, 10)
                continue
            data += payload
            if head[0] & 128 and opcode != 10:
                return json.loads(data)

    def until(self, *types):
        while True:
            message = self.read()
            if message.get("type") in types:
                return message

    def write(self, payload, opcode=1):
        mask = os.urandom(4)
        size = len(payload)
        head = bytes([128 | opcode, 128 | size]) if size < 126 else bytes([128 | opcode, 254]) + struct.pack(">H", size)
        self.socket.sendall(head + mask + bytes(b ^ mask[i % 4] for i, b in enumerate(payload)))

    def edit(self, version, action, args):
        self.write(json.dumps({"type": "op", "clientOpId": str(uuid.uuid4()), "baseVersion": version, "action": action,
                               "args": args}).encode())
        answer = self.until("accepted", "rejected", "busy", "error")
        if answer["type"] != "accepted":
            raise OSError(f"{action}: {answer}")
        return answer["version"]

    def close(self):
        try:
            self.socket.close()
        except OSError:
            pass


def open_copy(server, model, address):
    """What one person waits for: the copy, its editor and the first probabilities. Returns (editor, state, seconds)."""
    start = time.time()
    status, view = server.copy(model, address)
    if status != 201:
        raise OSError(f"no copy: {status} {view.get('code')} {view.get('message')}")
    editor = Editor(server, view["id"], address)
    state = {}
    while True:
        message = editor.read()
        state[message.get("type")] = message
        if message.get("type") == "beliefs":
            if message.get("error"):
                raise OSError(f"no probabilities: {message['error']}")
            return editor, state, time.time() - start


def percentile(values, p):
    return sorted(values)[min(len(values) - 1, int(p * len(values)))] if values else float("nan")


def trial_class(server, model, people):
    """Everybody at once, behind one address, which is harder than "within a minute" (#1339)."""
    times, refused, editors = [], [], []
    together = threading.Barrier(people)

    def person():
        together.wait()
        try:
            editor, _, seconds = open_copy(server, model, "203.0.113.7")
            editors.append(editor)
            times.append(seconds)
        except (OSError, ValueError) as error:
            refused.append(str(error))

    threads = [threading.Thread(target=person) for _ in range(people)]
    for thread in threads:
        thread.start()
    for thread in threads:
        thread.join()
    for editor in editors:
        editor.close()
    return {"people": people, "opened": len(times), "refused": len(refused), "reasons": sorted(set(refused))[:3],
            "seconds_median": round(percentile(times, .5), 1), "seconds_95": round(percentile(times, .95), 1),
            "seconds_max": round(max(times, default=float("nan")), 1)}


SIZES = ("SELECT pg_total_relation_size('network') + pg_total_relation_size('op') + pg_total_relation_size('snapshot'),"
         " coalesce((SELECT sum(octet_length(t::text)) FROM op t), 0);")


def trial_copies(server, model, copies, edits):
    """Storage per copy: what the database's tables grow by, and the text of the logged edits."""
    server.sql("VACUUM FULL;")
    before = [int(x) for x in server.sql(SIZES).split("|")]
    for number in range(copies):
        editor, state, _ = open_copy(server, model, f"10.{number // 250}.{number % 250}.1")
        nodes = state["state"]["data"]["nodes"] if "data" in state["state"] else state["state"]["nodes"]
        version = state["ready"]["version"]
        for turn in range(edits):
            node = random.choice(nodes)["name"]
            version = editor.edit(version, "move_node", {"name": node, "x": 100 + turn, "y": 100 + turn})
            time.sleep(0.25)  # a person, not a script: within the edit rate
        editor.close()
    server.sql("VACUUM FULL;")
    after = [int(x) for x in server.sql(SIZES).split("|")]
    return {"copies": copies, "edits_each": edits, "database_bytes_per_copy": (after[0] - before[0]) // copies,
            "logged_bytes_per_copy": (after[1] - before[1]) // copies}


def trial_editors(server, model, most):
    """Editors stay open, each on its own copy, four people to an address."""
    editors, reason = [], None
    for number in range(most):
        try:
            editors.append(open_copy(server, model, f"10.1.{number // 4}.1")[0])
        except (OSError, ValueError) as error:
            reason = str(error)
            break
    died = server.died()
    for editor in editors:
        editor.close()
    return {"opened": len(editors), "asked": most, "stopped_by": reason, "server_died": died}


def main():
    parser = argparse.ArgumentParser(description=__doc__, formatter_class=argparse.RawDescriptionHelpFormatter)
    parser.add_argument("--jar", required=True, help="the server's jar")
    parser.add_argument("--trials", default="class,copies,editors")
    parser.add_argument("--models", default=",".join(MODELS), help="names of MODELS, large, or paths of .net files")
    parser.add_argument("--people", type=int, default=40)
    parser.add_argument("--copies", type=int, default=40)
    parser.add_argument("--edits", type=int, default=20)
    parser.add_argument("--editors", type=int, default=200)
    parser.add_argument("--memory", default="1g")
    parser.add_argument("--cpus", default="1")
    parser.add_argument("--port", type=int, default=18890)
    parser.add_argument("--image", default="eclipse-temurin:21-jre")
    parser.add_argument("--out", help="also write the results to this JSON file")
    options = parser.parse_args()
    results = []
    for model in options.models.split(","):
        path = large_model() if model == "large" else MODELS.get(model, model)
        for trial in options.trials.split(","):
            with Server(options.jar, options.port, options.memory, options.cpus, options.image) as server:
                if trial == "class":
                    found = trial_class(server, path, options.people)
                elif trial == "copies":
                    found = trial_copies(server, path, options.copies, options.edits)
                else:
                    found = trial_editors(server, path, options.editors)
                server.measure()
                found = {"trial": trial, "model": os.path.basename(model), **found, "peak_memory_mib": round(server.peak),
                         "server_died": found.get("server_died") or server.died()}
            print(json.dumps(found), flush=True)
            results.append(found)
    if options.out:
        with open(options.out, "w") as file:
            json.dump(results, file, indent=1)


if __name__ == "__main__":
    main()
