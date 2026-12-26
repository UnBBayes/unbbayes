"""The checks of MEBN Learning 0.4.0 (#3994) on Windows, on GitHub's machine only: checks.py PACKAGES UNBBAYES_ZIP MEBN_ZIP OUT [part ...]. Nothing here is published."""

import filecmp
import hashlib
import json
import os
import shutil
import subprocess
import sys
import threading
import time
import traceback
import zipfile
from pathlib import Path

HERE = Path(__file__).resolve().parent
REPO = HERE.parent.parent
PACKAGES, CORE, MEBN, OUT = (Path(a).resolve() for a in sys.argv[1:5])
PARTS = sys.argv[5:]
VERSION = "0.4.0"
USER = Path(os.environ["RUNNER_TEMP"]) / "José da Silva"
WORK = USER / "Meus dados é"
UNB = USER / "UnBBayes"
BIN = USER / ".local" / "bin"
PROGRAM = BIN / "mebn-learning.exe"
CLASSES = Path(os.environ["RUNNER_TEMP"]) / "classes"
rows: list[tuple[str, str, str]] = []


def environment() -> dict[str, str]:
    """A Windows user whose folder has a space and an accent, and a PATH without Python or uv."""
    e = {k: v for k, v in os.environ.items() if not k.upper().startswith(("UV_", "PYTHON", "MEBN_", "UNBBAYES_", "PIP"))}
    windows = os.environ["SystemRoot"]
    git = Path(os.environ["ProgramFiles"]) / "Git" / "cmd"  # what Git's installer puts on PATH
    e.update(
        USERPROFILE=str(USER), HOME=str(USER), APPDATA=str(USER / "AppData/Roaming"), LOCALAPPDATA=str(USER / "AppData/Local"),
        JAVA_HOME=os.environ["JAVA_HOME"], PYTHONUTF8="0", UV_PYTHON_PREFERENCE="only-managed",
        PATH=os.pathsep.join([str(Path(os.environ["JAVA_HOME"]) / "bin"), str(BIN), str(git), windows + r"\System32", windows, windows + r"\System32\WindowsPowerShell\v1.0"]),
    )
    e.pop("PYTHONUTF8")
    return e


ENV = environment()


def row(what: str, ok: bool | None, detail: object = "") -> None:
    rows.append((what, "ok" if ok else "NOT TRIED" if ok is None else "FAIL", str(detail)))
    print(rows[-1], flush=True)


def left() -> list[str]:
    ps = "[Console]::OutputEncoding=[Text.Encoding]::UTF8; Get-CimInstance Win32_Process | Select-Object ProcessId,Name,CommandLine | ConvertTo-Json -Compress"
    o = subprocess.run(["powershell", "-NoProfile", "-Command", ps], capture_output=True).stdout.decode("utf-8", "replace")
    found = []
    for p in json.loads(o):
        name, line = p["Name"].lower(), p["CommandLine"] or ""
        if name in ("java.exe", "javaw.exe", "mebn-learning.exe") or name.startswith("python") and "mebn-learning" in line and "checks.py" not in line:
            found.append(f"{p['ProcessId']} {name} {line[:160]}")
    return found


def end_left() -> None:
    for x in left():
        subprocess.run(["taskkill", "/F", "/T", "/PID", x.split()[0]], capture_output=True)


def finished(name: str, wait: int = 8) -> list[str]:
    """Waits until the program has ended by itself, and says how long that took."""
    start, seen, remains = time.time(), [], left()
    while remains and time.time() - start < wait:
        seen.append(f"{time.time() - start:.0f} s: {len(remains)}")
        time.sleep(1)
        remains = left()
    row(f"{name}: what still ran ends by itself", not remains, f"all gone {time.time() - start:.0f} s after; processes before that: {seen}")
    return remains


def run(*command: object, cwd: Path = WORK, timeout: int = 1200, **env: str) -> tuple[int, str]:
    print(">", *command, flush=True)
    r = subprocess.run([str(c) for c in command], cwd=cwd, env={**ENV, **env}, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL, timeout=timeout)
    o = r.stdout.decode("utf-8", "replace")
    print(o[-3000:], "exit", r.returncode, flush=True)
    return r.returncode, o


def java(name: str, main: str, *args: object, language: str = "en", scale: str = "1", log: Path | None = None, wait: int = 1500, **env: str) -> tuple[int | None, str]:
    """A scenario in the real program; ends it by force when it says KILL."""
    out = OUT / name
    out.mkdir(parents=True, exist_ok=True)
    opens = [f"--add-opens={p}=ALL-UNNAMED" for p in ("java.base/java.security", "java.base/java.net")]
    where = {"en": ["-Duser.language=en", "-Duser.country=US"], "pt": ["-Duser.language=pt", "-Duser.country=BR"]}[language]
    command = ["java", *opens, f"-Duser.home={USER}", "-Dunbbayes.theme=light", *where, f"-Dunbbayes.home={UNB}", f"-Dsun.java2d.uiScale={scale}",
               "-Dstdout.encoding=UTF-8", "-Dstderr.encoding=UTF-8", "-cp", f"{CLASSES};{UNB / 'unbbayes.jar'};{UNB / 'lib'}\\*", main, str(out), *map(str, args)]
    print(">", name, main, *args, flush=True)
    start, said, killed = time.time(), [], []
    p = subprocess.Popen(command, cwd=REPO, env={**ENV, **env}, stdout=subprocess.PIPE, stderr=subprocess.STDOUT, stdin=subprocess.DEVNULL)

    def read() -> None:
        for raw in p.stdout or []:
            line = raw.decode("utf-8", "replace").rstrip()
            said.append(line)
            if line.startswith(("CHECK", "wrote")) or "Exception" in line:
                print("  ", line[:600], flush=True)
            if line.startswith("KILL "):
                r = subprocess.run(["taskkill", "/F", "/PID", line.split()[1]], capture_output=True, text=True)
                killed.append(r.returncode)

    reader = threading.Thread(target=read, daemon=True)
    reader.start()
    try:
        code: int | None = p.wait(wait)
    except subprocess.TimeoutExpired:
        code = None
        subprocess.run(["taskkill", "/F", "/T", "/PID", str(p.pid)], capture_output=True)
    reader.join(10)
    text = "\n".join(said)
    (OUT / f"{name}.txt").write_text(text, encoding="utf-8")
    if killed:  # the program notices it and stops (#3994)
        remains = finished(f"{name}, ended by force")
    else:
        time.sleep(4)
        remains = left()
    fails = [x for x in said if x.startswith("CHECK FAIL")]
    ok = (code == 0 or bool(killed)) and not fails
    row(f"{name}: the program", ok, f"exit {code}, {time.time() - start:.0f} s, scale {scale}" + (", ended by taskkill /F" if killed else "") + "".join("; " + f for f in fails))
    row(f"{name}: no process left", not remains, remains)
    end_left()
    return code, text


def checks_folder(name: str, killed: bool) -> None:
    d = USER / ".unbbayes" / "mebn-learning-checks"
    files = sorted(str(p.relative_to(d)) for p in d.rglob("*") if p.is_file()) if d.exists() else []
    only = not any(f.endswith((".csv", ".parquet")) for f in files)
    if killed:  # a program ended by force can't clear up; the next one that opens tables does, which reading-after-kill checks
        print("after taskkill:", files)
    else:
        row(f"{name}: only the choices are in mebn-learning-checks", only, files[:40])


def closed(name: str) -> Path:
    d = WORK / name
    d.mkdir(parents=True, exist_ok=True)
    subprocess.run(["icacls", str(d), "/deny", f"{os.environ['USERNAME']}:(OI)(CI)(WD,AD)"], check=True, capture_output=True)
    try:
        (d / "x").write_text("x")
        row(f"{name} can't be written in", False)
    except OSError as e:
        print("closed:", e)
    return d


def prepare() -> None:
    files = sorted(PACKAGES.iterdir())
    for f in files:
        print(hashlib.sha256(f.read_bytes()).hexdigest(), f.name)
    for d in (WORK, BIN, OUT, CLASSES, USER / "AppData/Roaming", USER / "AppData/Local/Temp"):
        d.mkdir(parents=True, exist_ok=True)
    zipfile.ZipFile(CORE).extractall(UNB)
    inner = [d for d in UNB.iterdir() if d.is_dir()]
    if not (UNB / "unbbayes.jar").exists():
        for x in list(inner[0].iterdir()):
            shutil.move(str(x), UNB)
    for z in (MEBN, next(PACKAGES.glob("*-dist.zip"))):
        zipfile.ZipFile(z).extractall(UNB / "plugins")
    shutil.copy(shutil.which("uv") or "", BIN / "uv.exe")  # where uv's own installer puts it
    sources = [*(REPO / "tools/docs-screenshots").glob("*.java"), *HERE.glob("*.java")]
    subprocess.run(["javac", "-nowarn", "-d", str(CLASSES), "-cp", f"{UNB / 'unbbayes.jar'};{UNB / 'lib'}\\*", *map(str, sources)], check=True)
    examples = REPO / "python/mebn-learning/examples"
    shutil.copytree(examples / "flights", WORK / "flights")
    shutil.copy(examples / "flights-choices.json", WORK)
    (WORK / "mt").mkdir()
    for e in ("ubf", "owl"):
        shutil.copy(REPO / f"examples/mebn/VehicleIdentification/VehicleIdentification.{e}", WORK / "mt")
    shutil.copy(REPO / "modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json", WORK / "mt")


def learn(name: str, folder: str, cache: str) -> None:
    code, said = run(PROGRAM, *LEARN, *DATE, folder, MEBN_LEARNING_CACHE=cache)
    row(f"{name}: learn-data", code == 0, said[-200:])


def install() -> None:
    release = PACKAGES.parent
    env = dict(WHEEL=str(next(PACKAGES.glob("*.whl"))), JAR=str(next(PACKAGES.glob("*.jar"))), UV_DIR=str(BIN), UV_TOOL_DIR=str(USER / "AppData/Roaming/uv/tools"),
               UV_TOOL_BIN_DIR=str(BIN), MEBN_LEARNING_CACHE=str(USER / "AppData/Local/checks-cache"), MEBN_LEARNING_BRIDGE_URL_BASE=release.as_uri())
    java("install", "WinInstall", "none", STAGE="install", **env)
    row("the installed program starts", VERSION in run(PROGRAM, "--version")[1])
    run(BIN / "uv.exe", "tool", "uninstall", "mebn-learning")
    wheel = "https://github.com/UnBBayes/unbbayes/releases/download/mebn-learning-v0.3.1/mebn_learning-0.3.1-py3-none-any.whl"
    code, _ = run(BIN / "uv.exe", "tool", "install", wheel)
    row("0.3.1 installs with its own line", code == 0 and "0.3.1" in run(PROGRAM, "--version")[1])
    cache = env.pop("MEBN_LEARNING_CACHE") + "-2"
    code, said = run(PROGRAM, "setup-java", MEBN_LEARNING_CACHE=cache)
    row("0.3.1's setup-java", code == 0, said[-200:])
    learn("a run of 0.3.1", "run-0.3.1", cache)
    java("update", "WinInstall", PROGRAM, STAGE="update", OLDER="0.3.1", MEBN_LEARNING_CACHE=cache, **env)
    row("after the update the program is the new one", VERSION in run(PROGRAM, "--version")[1])
    learn("the same tables with 0.4.0", "run-0.4.0", cache)
    differ = [f for f in ("scores.json", "learned/theory.json", "learned/learned.ubf", "learned/learned.owl")
              if (WORK / "run-0.3.1" / f).read_bytes() != (WORK / "run-0.4.0" / f).read_bytes()]
    print("different after the update:", differ)  # 0.4.0 can learn another model, and writes it in another way: nothing to fail on
    run(BIN / "uv.exe", "tool", "uninstall", "mebn-learning")
    server = subprocess.Popen([sys.executable, "-m", "http.server", "8765", "--bind", "127.0.0.1", "--directory", str(PACKAGES)], stdout=subprocess.DEVNULL, stderr=subprocess.DEVNULL)
    try:
        time.sleep(2)
        code, said = run(BIN / "uv.exe", "tool", "install", f"http://127.0.0.1:8765/{next(PACKAGES.glob('*.whl')).name}")
        pipx = shutil.which("pipx")
        if pipx:
            there = dict(PIPX_HOME=str(USER / "pipx"), PIPX_BIN_DIR=str(USER / "pipx-bin"))
            pcode, psaid = run(pipx, "install", f"http://127.0.0.1:8765/{next(PACKAGES.glob('*.whl')).name}", **there)
            row("the same with pipx", pcode == 0 and VERSION in run(USER / "pipx-bin" / "mebn-learning.exe", "--version")[1], psaid[-300:])
        else:
            row("the same with pipx", None, "no pipx on this machine")
    finally:
        server.kill()
    row("the line for a terminal (the wheel's web address, here from this machine) installs it", code == 0 and VERSION in run(PROGRAM, "--version")[1], said[-300:])


LEARN = ("learn-data", "flights", "--choices", "flights-choices.json")
DATE = ("--date", "flights.time_hour")


def there() -> None:
    """The later parts need the program, also when the update failed."""
    if not PROGRAM.exists() or VERSION not in run(PROGRAM, "--version")[1]:
        row("the program had to be installed by hand", bool(PARTS) and "install" not in PARTS, run(BIN / "uv.exe", "tool", "install", "--force", next(PACKAGES.glob("*.whl")))[1][-300:])
    if "install" not in PARTS:  # a job of its own: learn_data does it otherwise
        code, said = run(PROGRAM, "setup-java", "--url-base", PACKAGES.parent.as_uri())
        row("this job's setup-java", code == 0, said[-200:])


def learn_data() -> None:
    code, said = run(PROGRAM, *LEARN, *DATE, "too-early")
    row("updated in the terminal, no setup-java yet: learn-data says what to run and writes nothing", code != 0 and "setup-java" in said and not (WORK / "too-early").exists(), said[-300:])
    code, said = run(PROGRAM, "setup-java", "--url-base", PACKAGES.parent.as_uri())
    row("setup-java", code == 0, said[-200:])
    code, said = run(PROGRAM, *LEARN, "no-date")
    row("two columns of dates without --date: asks and writes nothing", code == 2 and "flights.time_hour" in said and "weather.time_hour" in said and not (WORK / "no-date").exists(), said[-500:])
    start = time.time()
    code, said = run(PROGRAM, *LEARN, *DATE, "full")
    took = time.time() - start
    row("two columns of dates with --date", code == 0, f"{took:.0f} s; {said[-200:]}")
    for f in ("report.md", "scores.json", "learned/theory.json"):
        if (WORK / "full" / f).exists():
            shutil.copy(WORK / "full" / f, OUT / f"full-{Path(f).name}")
    for name, share in (("early", 0.25), ("middle", 0.55), ("late", 0.85)):
        ctrl_c(f"learn-data stopped {name}", took * share, False, *LEARN, *DATE, f"stop-{name}")
        code, said = run(PROGRAM, *LEARN, *DATE, f"stop-{name}", "--continue")
        different = [f for f in ("report.md", "scores.json", "learned/learned.ubf", "learned/learned.owl", "learned/theory.json")
                     if (WORK / "full" / f).exists() and not ((WORK / f"stop-{name}" / f).exists() and filecmp.cmp(WORK / "full" / f, WORK / f"stop-{name}" / f, False))]
        row(f"--continue after the stop {name}: the same files as without a stop", code == 0 and not different, different)
    choices = json.loads((WORK / "flights-choices.json").read_text(encoding="utf-8"))
    print(json.dumps(choices)[:600])
    code, said = run(PROGRAM, "learn-data", "flights", "--choices", "flights-choices.json", *DATE, "--max-parents", "3", "second")
    report = (WORK / "second/report.md").read_text(encoding="utf-8") if code == 0 else said
    # the update's run of 0.3.1 is one test, 0.4.0's own choices the second (it also tries the most common value), three parents the third; the same choices again add nothing
    counts = [json.loads((WORK / d / "uses.json").read_text(encoding="utf-8"))["test_uses"] for d in ("run-0.3.1", "run-0.4.0", "full", "stop-late", "second") if (WORK / d).exists()]
    want = [1, 2, 2, 2, 3] if (WORK / "run-0.3.1").exists() else [1, 1, 2]
    row("each run says with how many different choices the test rows were used", code == 0 and counts == want and f"used for {want[-1]} tests" in report and "independent" in report, f"{counts}; {[x for x in report.splitlines() if 'independent' in x][:1]}")
    d = closed("pasta fechada é")
    code, said = run(PROGRAM, *LEARN, *DATE, d / "run")
    row("learn-data into a folder that can't be written in stops and names it", code != 0 and d.name in said and "Traceback" not in said, said[-400:])


def ctrl_c(name: str, after: float, wait_java: bool, *args: object, out: str | None = None) -> None:
    result = OUT / (name.replace(" ", "-") + ".json")
    command = [sys.executable, str(HERE / "ctrlc.py"), str(result), str(after), "1" if wait_java else "0", str(PROGRAM), *map(str, args)]
    hidden = subprocess.STARTUPINFO()
    hidden.dwFlags |= subprocess.STARTF_USESHOWWINDOW
    subprocess.run(command, cwd=WORK, env=ENV, creationflags=subprocess.CREATE_NEW_CONSOLE, startupinfo=hidden, timeout=300)
    time.sleep(3)
    r = json.loads(result.read_text())
    said = Path(str(result) + ".txt").read_text("utf-8", "replace")
    remains = left()
    stopped = r["sent"] and r["running"] and isinstance(r["exit"], int) and r["exit"] != 0
    row(f"Ctrl+C, {name}: stops, no process left", (None if not r["running"] else stopped and not remains and "Traceback" not in said and not (out and (WORK / out).exists())), f"{r} said {said[-250:]!r} left {remains}")
    end_left()


def ask() -> None:
    data = "full/check/data" if (WORK / "full/check/data").is_dir() else "full/check"
    a = ("ask", data, "full/learned/theory.json", "--node", "flights.late", "--key", "33401", "--out", "a.json")
    ctrl_c("ask", 0.15, True, *a, out="a.json")
    code, said = run(PROGRAM, *a)
    row("ask again answers", code == 0 and (WORK / "a.json").exists(), said[-300:])
    e = ("e2e", "--mtheory", "mt/VehicleIdentification.ubf", "--population", "mt/vehicle-identification-60.population.json", "--seed", "7", "--out", "e2e-run")
    ctrl_c("the full check e2e", 0.6, True, *e)
    code, said = run(PROGRAM, *e, "--continue")
    row("the full check goes on after the cancel, with the real Java side", code == 0, said[-300:])


def tutorials() -> None:
    for language in ("en", "pt"):
        for name, main in (("check", "MebnLearningCheck"), ("own", "MebnLearningOwnData")):
            shutil.rmtree(USER / ".unbbayes", ignore_errors=True)
            d = WORK / f"{name} {language}"
            (d / "VehicleIdentification").mkdir(parents=True)
            shutil.copytree(WORK / "flights", d / "flights")
            java(f"tutorial-{name}-{language}", main, PROGRAM, language=language, CHECK=str(d / "VehicleIdentification"), TABLES=str(d / "flights"))


def forced() -> None:
    """The program that started a learning run is ended by force. What it started has to stop soon, and the run can go on (#3994)."""
    d = WORK / "forced"
    d.mkdir()
    shutil.copytree(WORK / "flights", d / "flights")
    model, population = next(REPO.glob("examples/mebn/VehicleIdentification/VehicleIdentification.ubf")), next(REPO.glob("modules/unbbayes.learning.mebn/samples/vehicle-identification-60.population.json"))
    choices = REPO / "python/mebn-learning/examples/flights-choices.json"
    code, said = run(PROGRAM, "setup-java", "--url-base", PACKAGES.parent.as_uri())
    row("forced: setup-java", code == 0, said[-200:])

    def ended(name: str, command: tuple, ready, wait: float, variable: bool = True) -> None:  # noqa: ANN001
        """Starts the program as the window does and ends the starter by force `wait` seconds after `ready`."""
        starter = "import subprocess, sys; p = subprocess.Popen(sys.argv[1:], stdin=subprocess.PIPE, stdout=subprocess.PIPE, stderr=subprocess.STDOUT); [None for _ in p.stdout]; p.wait()"
        p = subprocess.Popen([sys.executable, "-c", starter, str(PROGRAM), *map(str, command)], cwd=WORK, env={**ENV, **({"MEBN_LEARNING_ENDS_WITH_INPUT": "1"} if variable else {})})
        begun = time.time()
        while time.time() - begun < 120 and p.poll() is None and not ready():
            time.sleep(0.05)
        time.sleep(wait)
        before = left()
        there = p.poll() is None
        subprocess.run(["taskkill", "/F", "/PID", str(p.pid)], capture_output=True)
        p.wait(20)
        killed, remains = time.time(), left()
        while remains and time.time() - killed < 200:
            remains = left()
        took = time.time() - killed
        java = sum("java.exe" in x for x in before)
        limit = 8 if variable else 200
        row(f"{name}{'' if variable else ', without the variable (as 0.3.0)'}: gone soon after its starter", there and bool(before) and not remains and took < limit, f"at most {took:.1f} s; {len(before)} processes before, {java} of them Java; left: {remains}")
        end_left()

    def files(folder: Path) -> dict[str, bytes]:
        changing = {"cost.json", "events.jsonl", "uses.json"}
        return {str(p.relative_to(folder)): p.read_bytes() for p in folder.rglob("*") if p.is_file() and p.name not in changing and "logs" not in p.relative_to(folder).parts}

    for name, steps, command in (("learn-data", ("learn", "test", "export"), lambda out: ("learn-data", d / "flights", out, "--choices", choices, "--date", "flights.time_hour", "--max-parents", "3")),
                                 ("e2e", ("sample", "learn", "compare"), lambda out: ("e2e", "--mtheory", model, "--population", population, "--seed", "7", "--out", out))):
        begun = time.time()
        code, said = run(PROGRAM, *command(d / f"{name}-whole"))
        whole = files(d / f"{name}-whole")
        row(f"{name}: a run without a stop", code == 0, f"{time.time() - begun:.0f} s; {said[-200:]}")
        for step, variable in (*((s, True) for s in steps), (steps[0], False)):
            out = d / f"{name}-{step}-{variable}"
            events = out / "events.jsonl"
            ended(f"{name} at {step}", (*command(out), "--progress", "json"), lambda e=events, s=step: e.exists() and f'"step": "{s}"' in e.read_text("utf-8"), 0.5, variable)
            last = json.loads(events.read_text("utf-8").splitlines()[-1])
            row(f"{name} at {step}: the last event", last["state"] == ("cancelled" if variable else "done"), last)
            if variable:
                code, said = run(PROGRAM, *command(out), "--continue")
                row(f"{name} at {step}: it goes on, with the same files as without a stop", code == 0 and files(out) == whole, f"exit {code} {said[-300:] if code else ''}")
    for variable in (True, False):
        ended("learn-data in its first second", ("learn-data", d / "flights", d / f"early-{variable}", "--choices", choices, "--date", "flights.time_hour"), lambda: True, 1.0, variable)
        both = d / f"both-{variable}.json"
        ended("ask-both", ("ask-both", d / "e2e-whole", "--node", "ObjectType", "--entity", "o1", "--out", both), lambda: any("java.exe" in x for x in left()), 0.3, variable)
        row(f"ask-both, variable {variable}: an answer was written", both.exists() != variable, both.exists())
    windows(True)


def windows(only_kill: bool = False) -> None:
    for name, mode, end, language, scale in (("reading-close", "tables", "close", "en", "1"), ("reading-quit", "tables", "quit", "en", "1"), ("reading-kill", "tables", "kill", "en", "1"),
                                             ("reading-after-kill", "tables", "close", "en", "1"), ("own-125", "own", "quit", "en", "1.25"), ("check-150", "check", "quit", "en", "1.5"),
                                             ("check-125-pt", "check", "kill", "pt", "1.25"), ("own-150-pt", "own", "kill", "pt", "1.5")):
        if only_kill and end != "kill":
            continue
        d = WORK / name
        (d / "VehicleIdentification").mkdir(parents=True)
        shutil.copytree(WORK / "flights", d / "flights")
        java(name, "WinCheck", PROGRAM, language=language, scale=scale, MODE=mode, END=end, ROBOT="1", CHECK=str(d / "VehicleIdentification"), TABLES=str(d / "flights"), CLOSED=str(closed(f"{name} fechada é")))
        checks_folder(name, end == "kill")


def columns() -> None:
    """What is new in 0.4.0, as a user does it in the window: the most common paint of a town's houses, and the hour of a link, ticked, learned and asked with another hour."""
    code, said = run(PROGRAM, "setup-java", "--url-base", PACKAGES.parent.as_uri())
    row("columns: setup-java", code == 0, said[-200:])
    made = WORK / "made"
    made.mkdir()
    subprocess.run([sys.executable, str(REPO / "tools/docs-screenshots/mebn_learning_tables.py"), str(REPO / "modules/unbbayes.learning.mebn/src/main/resources/unbbayes/learning/mebn/gui/example"), str(made)], check=True)
    for language in ("en", "pt"):
        d = WORK / f"columns {language}"
        d.mkdir()
        shutil.copytree(REPO / "python/mebn-learning/examples/towns", d / "towns")
        shutil.copytree(made, d / "made")
        for name, main, tables in (("towns", "MebnLearningMostCommon", d / "towns"), ("hour", "MebnLearningKeyColumns", d / "made")):
            code, said = java(f"{name}-{language}", main, PROGRAM, language=language, TABLES=str(tables))
            if name == "hour":
                row(f"hour-{language}: the question with another hour has an answer", "ANSWER " in said, [x for x in said.splitlines() if x.startswith("ANSWER")])


def temp() -> Path:
    """Java's and Python's temporary folder for the programs that are started here."""
    return Path(subprocess.run([sys.executable, "-c", "import tempfile; print(tempfile.gettempdir())"], env=ENV, capture_output=True, text=True, check=True).stdout.strip())


def question() -> None:
    """The whole UnBBayes is ended by force during a question and started again: what is left at both places where questions are, or were, kept (#3994)."""
    code, said = run(PROGRAM, "setup-java", "--url-base", PACKAGES.parent.as_uri())
    row("question: setup-java", code == 0, said[-200:])
    d = WORK / "question"
    d.mkdir()
    shutil.copytree(WORK / "flights", d / "flights")
    tmp, places = temp(), USER / ".unbbayes" / "mebn-learning-questions"
    before = set(tmp.iterdir())
    java("ask-kill", "WinAsk", PROGRAM, STAGE="kill", TABLES=str(d / "flights"))
    kept = [p for p in places.rglob("*") if p.is_file()]
    row("ended by force: the question's folder is still there", any(p.name == "known.json" for p in kept), [str(p.relative_to(places)) for p in kept])
    new = [p for p in tmp.iterdir() if p not in before]
    values = [str(f.relative_to(tmp)) for p in new for f in ([p] if p.is_file() else p.rglob("*")) if f.name in ("known.json", "findings.json", "out.json")]
    row("ended by force: nothing of the question in the temporary folder", not values and not any("mebn-learning" in p.name for p in new), f"{values}; new there: {[p.name for p in new]}")
    # what 0.2.0 and 0.3.0 left there: an old one goes, a new one can still be in use, and other names are not ours
    old, young, other = tmp / "mebn-learning-ask4711", tmp / "mebn-learning-ask4712", tmp / "mebn-learning-asked"
    for p in (old, young, other):
        p.mkdir()
        (p / "known.json").write_text("{}", encoding="utf-8")
        if p != young:
            os.utime(p, (time.time() - 2 * 86400,) * 2)
    java("ask-again", "WinAsk", PROGRAM, STAGE="again")
    kept = [str(p.relative_to(places)) for p in places.rglob("*") if p.is_file()]
    row("started again: nothing of a question is left in .unbbayes", not kept, kept)
    row("started again: the old folder of 0.3.0 is gone from the temporary folder, a new one and another name stay", not old.exists() and (young / "known.json").exists() and (other / "known.json").exists(),
        f"old {old.exists()}, new {young.exists()}, other name {other.exists()}")


def main() -> int:
    start = time.time()
    prepare()
    for part in (install, there, learn_data, ask, tutorials, windows, forced, question, columns):
        if part.__name__ not in (PARTS or ("install", "there", "learn_data", "ask", "tutorials", "windows", "question", "columns")):
            continue
        begun = time.time()
        try:
            part()
        except Exception:
            row(part.__name__, False, traceback.format_exc()[-900:])
        print(f"== {part.__name__}: {time.time() - begun:.0f} s", flush=True)
    lines = ["| Check | Result | Details |", "|---|---|---|"] + ["| " + " | ".join(c.replace("|", "/").replace("\r", "").replace("\n", " ") for c in r) + " |" for r in rows]
    (OUT / "results.md").write_text("\n".join(lines), encoding="utf-8")
    with open(os.environ["GITHUB_STEP_SUMMARY"], "a", encoding="utf-8") as f:
        f.write("\n".join(lines) + f"\n\n{time.time() - start:.0f} s\n")
    return any(r[1] == "FAIL" for r in rows)


if __name__ == "__main__":
    sys.exit(main())
