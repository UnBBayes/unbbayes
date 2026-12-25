"""Runs a command in a console of its own and presses Ctrl+C there. ctrlc.py RESULT.json AFTER_SECONDS WAIT_FOR_JAVA(0|1) COMMAND... Started by checks.py."""

import ctypes
import json
import subprocess
import sys
import time

result, after, java, command = sys.argv[1], float(sys.argv[2]), sys.argv[3] == "1", sys.argv[4:]
kernel = ctypes.windll.kernel32
kernel.SetConsoleCtrlHandler(None, False)  # GitHub starts a step with Ctrl+C switched off, and a child inherits that
with open(result + ".txt", "wb") as said:
    p = subprocess.Popen(command, stdout=said, stderr=subprocess.STDOUT)
    seen, start = False, time.time()
    while java and not seen and p.poll() is None and time.time() - start < 120:
        o = subprocess.run(["tasklist", "/FI", "IMAGENAME eq java.exe", "/NH"], capture_output=True, text=True, stdin=subprocess.DEVNULL).stdout
        seen = "java.exe" in o
    time.sleep(after)
    running = p.poll() is None
    kernel.SetConsoleCtrlHandler(None, True)  # after the start: a child would inherit it
    sent = kernel.GenerateConsoleCtrlEvent(0, 0)  # Ctrl+C to all in this console
    try:
        code = p.wait(60)
    except subprocess.TimeoutExpired:
        code = "still running after 60 s"
        p.kill()
with open(result, "w") as f:
    json.dump({"sent": bool(sent), "running": running, "java seen": seen, "exit": code, "ended after": round(time.time() - start, 1)}, f)
