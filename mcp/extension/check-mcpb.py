#!/usr/bin/env python3
"""Checks a built .mcpb the way Claude Desktop will use it (UnBBayes#1022, the 1.0 "not enabling" blocker).

    mcp/extension/check-mcpb.py unbbayes-mcp-extension.mcpb

1. Unpacks it and lints manifest.json: no required user_config, every ${...} placeholder is one Claude
   Desktop fills (__dirname, HOME, user_config.<a declared setting>).
2. Resolves server.mcp_config as Claude Desktop does, twice: with the settings' defaults, and with every
   setting unset (blank), which is an install with nothing saved.
3. Launches each resolved command with an empty HOME of its own, sends initialize and tools/list, and checks
   the answers: the tool count is the manifest's, the server named itself, and the folder it works in exists.
Needs python3 and Java 17+ on the machine; writes only into temporary folders.
"""
import json, os, re, shutil, struct, subprocess, sys, tempfile, zipfile

PLACEHOLDER = re.compile(r"\$\{([^}]*)\}")


def fail(msg):
    print("check-mcpb: FAIL: " + msg, file=sys.stderr)
    sys.exit(1)


def expand(text, values):
    def one(m):
        name = m.group(1)
        if name not in values:
            fail("unknown placeholder ${%s} in the manifest" % name)
        return values[name]
    return PLACEHOLDER.sub(one, text)


def lint(manifest):
    settings = manifest.get("user_config", {})
    for key, spec in settings.items():
        if spec.get("required"):
            fail("user_config.%s is required: an install with no saved settings is not enabled" % key)
    known = {"__dirname", "HOME"} | {"user_config." + k for k in settings}
    for m in PLACEHOLDER.finditer(json.dumps(manifest["server"]["mcp_config"]) + json.dumps(settings)):
        if m.group(1) not in known:
            fail("placeholder ${%s} is not one Claude Desktop fills" % m.group(1))


def resolve(manifest, folder, home, use_defaults):
    values = {"__dirname": folder, "HOME": home}
    for key, spec in manifest.get("user_config", {}).items():
        default = spec.get("default", "")
        value = expand(str(default), values) if use_defaults and default != "" else ""
        values["user_config." + key] = str(value).lower() if isinstance(default, bool) else value
    cfg = manifest["server"]["mcp_config"]
    platform = {"linux": "linux", "darwin": "darwin"}.get(sys.platform, "win32")
    cfg = dict(cfg, **cfg.get("platform_overrides", {}).get(platform, {}))
    command = expand(cfg["command"], values)
    args = [expand(a, values) for a in cfg.get("args", [])]
    env = {k: expand(v, values) for k, v in cfg.get("env", {}).items()}
    return command, args, env


def run(command, args, env, home, want_tools):
    full = dict(os.environ, HOME=home, USERPROFILE=home)
    full.update(env)
    proc = subprocess.Popen([command] + args, stdin=subprocess.PIPE, stdout=subprocess.PIPE,
                            stderr=subprocess.PIPE, env=full, text=True)
    requests = "\n".join([
        '{"jsonrpc":"2.0","id":1,"method":"initialize","params":{"protocolVersion":"2025-06-18","capabilities":{},"clientInfo":{"name":"check-mcpb","version":"1"}}}',
        '{"jsonrpc":"2.0","method":"notifications/initialized"}',
        '{"jsonrpc":"2.0","id":2,"method":"tools/list"}']) + "\n"
    try:
        out, err = proc.communicate(requests, timeout=60)
    except subprocess.TimeoutExpired:
        proc.kill()
        fail("the server did not answer within 60 s")
    answers = {}
    for line in out.splitlines():
        if line.strip():
            msg = json.loads(line)
            answers[msg.get("id")] = msg
    if 1 not in answers or "serverInfo" not in answers[1].get("result", {}):
        fail("initialize was not answered (stderr: %s)" % err.strip()[:300])
    tools = answers.get(2, {}).get("result", {}).get("tools", [])
    if len(tools) != want_tools:
        fail("tools/list returned %d tools, the manifest lists %d" % (len(tools), want_tools))
    return answers[1]["result"]["serverInfo"], len(tools), err


def main():
    if len(sys.argv) != 2:
        fail("usage: check-mcpb.py FILE.mcpb")
    work = tempfile.mkdtemp(prefix="check-mcpb-")
    try:
        folder = os.path.join(work, "ext")
        with zipfile.ZipFile(sys.argv[1]) as z:
            z.extractall(folder)
        for name in ("server/unbbayes-mcp",):
            os.chmod(os.path.join(folder, name), 0o755)
        with open(os.path.join(folder, "manifest.json")) as f:
            manifest = json.load(f)
        lint(manifest)
        # the icon the manifest names ships in the bundle, as a 512 px PNG (#1273)
        icon = os.path.join(folder, manifest.get("icon", "icon.png"))
        if not os.path.isfile(icon):
            fail("the manifest's icon %s is not in the bundle" % manifest.get("icon"))
        with open(icon, "rb") as f:
            head = f.read(24)
        if head[:8] != b"\x89PNG\r\n\x1a\n" or struct.unpack(">II", head[16:24]) != (512, 512):
            fail("the icon is not a 512 x 512 PNG")
        want = len(manifest["tools"])
        for label, defaults in (("with the settings' defaults", True), ("with no saved settings", False)):
            home = os.path.join(work, "home-" + ("d" if defaults else "u"))
            os.makedirs(home)
            command, args, env = resolve(manifest, folder, home, defaults)
            info, count, err = run(command, args, env, home, want)
            if not os.path.isdir(os.path.join(home, "Documents", "UnBBayes")) and not defaults:
                fail("with no saved settings the default folder Documents/UnBBayes was not made")
            if "log4j" in err.lower():
                fail("log4j noise on stderr: " + err.strip()[:300])
            print("check-mcpb: %s: %s %s answered, %d tools" % (label, info.get("name"), info.get("version"), count))
        print("check-mcpb: OK")
    finally:
        shutil.rmtree(work, ignore_errors=True)


main()
