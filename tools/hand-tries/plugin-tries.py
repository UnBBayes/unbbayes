#!/usr/bin/env python3
"""Runs PluginTries.java in the app as built: the plug-in manager's install, update and remove, with real restarts (issue #4938).

It builds the agent, unzips the app into a folder with a space and an accent, makes the plug-in ZIPs and the lists, serves them
on 127.0.0.1 and starts the app with a user's folder that has both too. Run at the top of a checkout in which the app and
unbbayes.metaphor's ZIP are built, as .github/workflows/windows-tries.yml does. GitHub's Windows and Mac computers only.
Standard library only.
"""
import functools
import glob
import hashlib
import http.server
import io
import json
import os
import re
import shutil
import subprocess
import sys
import threading
import time
import zipfile
from pathlib import Path

ROOT = Path(__file__).resolve().parents[2]
sys.path.append(str(ROOT / "tools" / "release"))
import plugin_list  # noqa: E402

NEW, BROUGHT = "unbbayes.metaphor", "unbbayes.prs.msbn"


def version_of(data):
    """The version in the plugin.xml of a ZIP."""
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        manifest = next(n for n in archive.namelist() if re.fullmatch(r"[^/]+/plugin\.xml", n))
        return re.search(r'<plugin\s[^>]*?\sversion="([^"]+)"', archive.read(manifest).decode("utf-8")).group(1)


def newer(version):
    """The version after this one: 1.3.2 gives 1.3.3."""
    numbers = version.split(".")
    numbers[-1] = str(int(numbers[-1]) + 1)
    return ".".join(numbers)


def zipped(name, files):
    """A plug-in's ZIP with the next version, from a list of (path in the plug-in's folder, content)."""
    old = dict(files)["plugin.xml"].decode("utf-8")
    version = newer(re.search(r'<plugin\s[^>]*?\sversion="([^"]+)"', old).group(1))
    buffer = io.BytesIO()
    with zipfile.ZipFile(buffer, "w", zipfile.ZIP_DEFLATED) as archive:
        for path, content in files:
            if path == "plugin.xml":
                content = re.sub(r'(<plugin\s[^>]*?\sversion=")[^"]+"', r'\g<1>%s"' % version, old, count=1).encode("utf-8")
            archive.writestr(f"{name}-{version}/{path}", content)
    return buffer.getvalue()


def release(name, data, served, address):
    """The entry of one version in the list; its ZIP is put where the server has it."""
    version = version_of(data)
    file = f"v1/{name}-{version}.zip"  # the program takes a file only under a folder, as a release's tag
    (served / file).parent.mkdir(exist_ok=True)
    (served / file).write_bytes(data)
    about = plugin_list.read_zip(name, version, data, "4.0.0")
    return {"version": version, **about, "file": address + file, "size": len(data), "sha256": hashlib.sha256(data).hexdigest()}


def write_list(path, releases):
    plugins = {}
    for name, versions in releases.items():
        page = json.loads((ROOT / "plugin-pages" / name / "page.json").read_text(encoding="utf-8"))
        page.pop("screenshots", None)
        plugins[name] = {**page, "versions": versions}
    path.write_text(json.dumps({"format": 1, "plugins": plugins}), encoding="utf-8")


def lists(app, served, address):
    """plugins1.json offers the new plug-in; plugins2.json a newer one of it, and of one that the app brings."""
    data = Path(glob.glob(str(ROOT / "modules" / NEW / "target" / "*-dist.zip"))[0]).read_bytes()
    with zipfile.ZipFile(io.BytesIO(data)) as archive:
        update = zipped(NEW, [(n.split("/", 1)[1], archive.read(n)) for n in archive.namelist() if not n.endswith("/")])
    folder = next(p.parent for p in app.rglob("plugin.xml") if p.parent.name.split("-")[0] == BROUGHT)
    brought = zipped(BROUGHT, [(p.relative_to(folder).as_posix(), p.read_bytes()) for p in folder.rglob("*") if p.is_file()])
    first = release(NEW, data, served, address)
    write_list(served / "plugins1.json", {NEW: [first]})
    write_list(served / "plugins2.json", {NEW: [release(NEW, update, served, address), first],
                                          BROUGHT: [release(BROUGHT, brought, served, address)]})
    shutil.copy(served / "plugins1.json", served / "plugins.json")


class Quiet(http.server.SimpleHTTPRequestHandler):
    def log_message(self, *args):
        pass


def main():
    system = os.environ.get("RUNNER_OS")
    if os.environ.get("RUNNER_ENVIRONMENT") != "github-hosted" or system not in ("Windows", "macOS"):
        sys.exit("runs on GitHub's Windows and Mac computers only")
    mac = system == "macOS"
    work = ROOT / "target" / "plugin-tries"
    shutil.rmtree(work, ignore_errors=True)
    classes, out, served = work / "classes", work / "pictures", work / "served"
    for folder in (classes, out, served):
        folder.mkdir(parents=True)
    sources = [str(ROOT / "tools" / "hand-tries" / n) for n in ("HandTries.java", "PluginTries.java")]
    subprocess.run(["javac", "-encoding", "UTF-8", "-d", str(classes), *sources], check=True)
    (work / "manifest").write_text("Premain-Class: PluginTries\n")
    jar = work / "plugin-tries.jar"
    subprocess.run(["jar", "--create", "--file", str(jar), "--manifest", str(work / "manifest"), "-C", str(classes), "."], check=True)

    unzipped = work / "App João"
    platform = "macos-aarch64" if mac else "windows-x64"
    app_zip = glob.glob(str(ROOT / "target" / "desktop-release" / f"unbbayes-*-{platform}.zip"))[0]
    if mac:  # keeps the app's links and which files can be run
        subprocess.run(["ditto", "-x", "-k", app_zip, str(unzipped)], check=True)
        exe = next(unzipped.rglob("UnBBayes.app/Contents/MacOS/UnBBayes"))
        app = exe.parent.parent
    else:
        with zipfile.ZipFile(app_zip) as archive:
            archive.extractall(unzipped)
        exe = next(unzipped.rglob("UnBBayes.exe"))
        app = exe.parent
    home = work / "João Silva"
    home.mkdir()

    server = http.server.ThreadingHTTPServer(("127.0.0.1", 0), functools.partial(Quiet, directory=str(served)))
    address = "http://127.0.0.1:%d/" % server.server_address[1]
    threading.Thread(target=server.serve_forever, daemon=True).start()
    lists(app, served, address)

    env = dict(os.environ, PLUGIN_TRIES_ADDRESS=address, PLUGIN_TRIES_SERVED=str(served), PLUGIN_TRIES_JAR=str(jar),
               PLUGIN_TRIES_JAVA=shutil.which("java"),
               JAVA_TOOL_OPTIONS=f'-javaagent:{jar.as_posix()}={out.as_posix()} "-Duser.home={home}"')
    if mac:
        env["LANG"] = "en_US.UTF-8"  # so that the accent in the folder's name survives the options
    else:  # the runner's own console window would cover the app
        subprocess.run(["powershell.exe", "-NoProfile", "-Command", "(New-Object -ComObject Shell.Application).MinimizeAll()"], check=True)
    console = out / "console-first-start.txt"
    with open(console, "wb") as log:
        first = subprocess.Popen([str(exe)], env=env, stdout=log, stderr=subprocess.STDOUT)
    done = out / "done"
    end = time.monotonic() + 900
    while not done.exists() and time.monotonic() < end:
        first.poll()  # collects it once it has ended: on a Mac it would stay listed, and look alive to the next one
        time.sleep(2)
    server.shutdown()
    report = out / "report.txt"
    print(report.read_text(encoding="utf-8", errors="replace") if report.exists() else "no report")
    # the first process has ended by now: its console is what the first start said
    said = console.read_text(encoding="utf-8", errors="replace")
    errors = [line for line in said.splitlines() if re.search(r"\b(ERROR|SEVERE)\b|Exception\b", line)]
    print(("FAIL" if errors else "PASS") + " 1 the console names no error", *errors[:20], sep="\n")
    passed = done.exists() and done.read_text() == "passed" and not errors
    if not done.exists():
        print("FAIL the tries didn't finish in 15 minutes")
        subprocess.run(["pkill", "-f", "MacOS/UnBBayes"] if mac else ["taskkill", "/F", "/IM", "UnBBayes.exe"], check=False)
    sys.exit(0 if passed else 1)


if __name__ == "__main__":
    main()
