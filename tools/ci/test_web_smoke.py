"""tools/release/web/smoke-test.sh against a stand-in for curl: the live channel's check in every terminal's language."""
import json
import os
import pathlib
import subprocess
import tempfile
import unittest

ROOT = pathlib.Path(__file__).resolve().parents[2]
SMOKE = ROOT / "tools" / "release" / "web" / "smoke-test.sh"
STATE = json.dumps({"type": "state", "nodes": [{"name": "A"}], "note": "x" * 1400}, separators=(",", ":")).encode()

CURL = """#!/bin/sh
for a; do case "$a" in
  */actuator/health) echo '{"status":"UP"}'; exit;;
  */api/info) echo '{"version":"1","coreVersion":"2"}'; exit;;
  */api/networks\?limit=1) exit;;
  */import) echo '{"id":"n1"}'; exit;;
  */ws/networks/n1) cat "$FRAME"; exit;;
  */query) echo '{"data":{"posteriors":{"D":[0.640766]}}}'; exit;;
esac; done
exit 1
"""


def frame(payload):
    """The server's answer to the handshake and its first message; 0x81 and a length such as 0x05c8 are not UTF-8."""
    return b"HTTP/1.1 101 \r\nUpgrade: websocket\r\n\r\n\x81\x7e" + len(payload).to_bytes(2, "big") + payload


class WebSmokeTest(unittest.TestCase):
    def smoke(self, answer, language):
        with tempfile.TemporaryDirectory() as d:
            curl = pathlib.Path(d, "curl")
            curl.write_text(CURL)
            curl.chmod(0o755)
            pathlib.Path(d, "frame").write_bytes(answer)
            env = {k: v for k, v in os.environ.items() if not k.startswith("LC_")}
            env.update(PATH=d + os.pathsep + env["PATH"], FRAME=d + "/frame", SMOKE_ALLOW_REMOTE="1", LANG=language)
            return subprocess.run([str(SMOKE), "http://127.0.0.1:1"], env=env, capture_output=True, text=True, errors="replace", timeout=60)

    def test_finds_the_nodes_in_every_language(self):
        for language in ("C", "C.UTF-8", "en_US.UTF-8", "pt_BR.UTF-8"):
            with self.subTest(language):
                done = self.smoke(frame(STATE), language)
                self.assertEqual(0, done.returncode, done.stderr)
                self.assertIn("nodes received", done.stdout)

    def test_still_fails_without_nodes_or_without_the_handshake(self):
        done = self.smoke(frame(b'{"type":"busy"}'), "C.UTF-8")
        self.assertEqual(1, done.returncode)
        self.assertIn("sent no nodes", done.stderr)
        done = self.smoke(b"HTTP/1.1 403 \r\n\r\n", "C.UTF-8")
        self.assertEqual(1, done.returncode)
        self.assertIn("handshake refused", done.stderr)


if __name__ == "__main__":
    unittest.main()
