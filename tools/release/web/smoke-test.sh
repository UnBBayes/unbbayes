#!/usr/bin/env bash
# Smoke test of a running web service (#973): it is healthy, listens on 127.0.0.1 only, imports
# Asia and answers a query with the desktop's number. Used by .github/workflows/web-release.yml on
# the jar and on the Docker image.
#   tools/release/web/smoke-test.sh http://127.0.0.1:8080 [port]
set -euo pipefail
base="${1:?base URL, e.g. http://127.0.0.1:8080}"
port="${2:-8080}"
root="$(cd "$(dirname "$0")/../../.." && pwd)"

for _ in $(seq 1 60); do
  if curl -fsS "$base/actuator/health" 2>/dev/null | grep -q '"UP"'; then break; fi
  sleep 2
done
curl -fsS "$base/actuator/health" | grep -q '"UP"' || { echo "not healthy at $base" >&2; exit 1; }
echo "healthy"

# SMOKE_ALLOW_REMOTE=1: the service is meant to listen beyond this computer (behind a host's proxy,
# unbbayes.web.allow-remote=true, #1266), or $base is a public URL: the listen check does not apply
check_listening() {
# no login yet (design D10): nothing may listen on another interface
# (read from /proc/net/tcp*, so it needs no ss or netstat; inside a container, check from the host)
listening="$(python3 - "$port" <<'PY'
import sys
port = int(sys.argv[1])
for table in ("/proc/net/tcp", "/proc/net/tcp6"):
    try:
        rows = open(table).read().splitlines()[1:]
    except OSError:
        continue
    for row in rows:
        local, state = row.split()[1], row.split()[3]
        address, p = local.split(":")
        if int(p, 16) == port and state == "0A":  # LISTEN
            if len(address) == 8:
                ip = ".".join(str(int(address[i:i + 2], 16)) for i in (6, 4, 2, 0))
            else:
                ip = "v6:" + address
            print(ip)
PY
)"
echo "listening on: ${listening:-nothing}"
[ -n "$listening" ] || { echo "nothing listens on port $port" >&2; exit 1; }
if echo "$listening" | grep -vqxE '127\.0\.0\.1|v6:0000000000000000FFFF00000100007F'; then
  echo "port $port is open beyond 127.0.0.1" >&2
  exit 1
fi
}
if [ "${SMOKE_ALLOW_REMOTE:-}" = "1" ]; then
  echo "listen check skipped (SMOKE_ALLOW_REMOTE=1)"
else
  check_listening
fi

curl -fsS "$base/api/info" | python3 -c 'import json,sys; i=json.load(sys.stdin); print("version", i["version"], "core", i["coreVersion"])'

# With sign-in on (#1353) a script without cookies may not make a network, so this does what a visitor's page does and works as
# a guest: the server's token cookie goes back in a header, and importing answers with the guest's own cookie. With sign-in off
# there is no such token, and nothing more is sent.
headers="$(mktemp)"
trap 'rm -f "$headers"' EXIT
cookies() {  # the cookies that the answer with these headers set, as a Cookie header has them
  python3 - "$headers" <<'PY'
import sys
lines = open(sys.argv[1], encoding="latin-1").read().splitlines()
print("; ".join(l.split(":", 1)[1].split(";")[0].strip() for l in lines if l.lower().startswith("set-cookie:")))
PY
}
curl -fsS -D "$headers" -o /dev/null "$base/api/networks?limit=1"
cookie="$(cookies)"
token="$(tr ';' '\n' <<< "$cookie" | sed -n 's/^ *__Host-XSRF-TOKEN=//p')"
visitor=(-H "Origin: $base")
[ -z "$token" ] || visitor+=(-H "X-XSRF-TOKEN: $token")

id="$(curl -fsS -D "$headers" "${visitor[@]}" ${token:+-H "Cookie: $cookie"} -F "file=@$root/examples/bn/net/asia.net" "$base/api/networks/import" \
  | python3 -c 'import json,sys; print(json.load(sys.stdin)["id"])')"
if [ -n "$token" ]; then
  visitor+=(-H "Cookie: $cookie; $(cookies)")
  echo "imported asia.net as $id, as a guest: sign-in is on"
else
  echo "imported asia.net as $id"
fi

# The live channel (#1866): a browser opens /ws/networks/<id> with the page's own Origin and gets the
# network's nodes first. Behind a TLS-ending proxy (Cloud Run) this was refused with 403 and the editor
# stayed on "Connecting...", while every REST call above passed. LC_ALL=C: the frame's length bytes are not valid UTF-8,
# and in a UTF-8 terminal on a Mac grep misses the line they are on. curl reads the first frame and stops. HTTP/1.1 is forced: over HTTPS curl would pick h2, which Google's frontend answers with 400.
frame="$(curl -sS --http1.1 -m 5 --no-buffer -i -H 'Connection: Upgrade' -H 'Upgrade: websocket' \
  -H 'Sec-WebSocket-Version: 13' -H 'Sec-WebSocket-Key: dGhlIHNhbXBsZSBub25jZQ==' \
  "${visitor[@]}" "$base/ws/networks/$id" 2>/dev/null | LC_ALL=C strings || true)"
echo "$frame" | head -1 | LC_ALL=C grep -q ' 101' || { echo "WebSocket handshake refused at $base: $(echo "$frame" | head -1)" >&2; exit 1; }
echo "$frame" | LC_ALL=C grep -q '"nodes":\[' || { echo "WebSocket sent no nodes at $base" >&2; exit 1; }
echo "WebSocket: handshake 101, nodes received"

# P(D = yes | X = yes) as the desktop computes it (web/client/e2e/fixtures/desktop.json)
curl -fsS -X POST "${visitor[@]}" -H 'Content-Type: application/json' -d '{"evidence":{"X":"yes"},"targets":["D"]}' \
  "$base/api/networks/$id/query" \
  | python3 -c '
import json, sys
answer = json.load(sys.stdin)
posteriors = answer["data"]["posteriors"]
d = posteriors[0] if isinstance(posteriors, list) else posteriors["D"]
p = d["probabilities"][0] if isinstance(d, dict) else d[0]
assert abs(p - 0.640766) < 1e-5, f"P(D=yes | X=yes) = {p}, desktop 0.640766"
print(f"P(D=yes | X=yes) = {p:.6f}, as on the desktop")
'
echo "smoke test passed"
