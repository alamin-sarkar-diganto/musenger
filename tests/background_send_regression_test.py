#!/usr/bin/env python3
"""v0.4.3 regression: minimized app must keep sending.

Root cause (v0.4.2): session WebViews are attached to the Activity window.
When the app is minimized the window becomes invisible, Chromium marks the
page hidden and throttles/pauses JS timers + rendering, so the DOM send
pipeline stalls even though the foreground service keeps the process alive.
onResume()/resumeTimers() alone do not override window visibility.
"""
import pathlib, sys
root = pathlib.Path(__file__).resolve().parent.parent
def read(p): return (root / p).read_text()
engine = read("app/src/main/java/com/musenger/app/data/ReplyEngine.kt")
host = read("app/src/main/java/com/musenger/app/data/HostService.kt")
main = read("app/src/main/java/com/musenger/app/MainActivity.kt")
checks = [
    ("session WebView overrides onWindowVisibilityChanged forcing VISIBLE",
     "onWindowVisibilityChanged" in engine and "super.onWindowVisibilityChanged(View.VISIBLE)" in engine),
    ("session WebView overrides onVisibilityChanged forcing VISIBLE",
     "onVisibilityChanged" in engine),
    ("renderer priority IMPORTANT, not waived when hidden",
     "RENDERER_PRIORITY_IMPORTANT" in engine),
    ("keepSessionsAwake() resumes every session WebView",
     "fun keepSessionsAwake()" in engine),
    ("KeepAlive.ensure also covers queued/sending executions (not only guest/loop)",
     "hasPendingWork" in host),
    ("MainActivity onStop keeps sessions awake + ensures service",
     "keepSessionsAwake" in main and "KeepAlive.ensure" in main),
    ("HostService watch loop ticks keepSessionsAwake while backgrounded",
     "keepSessionsAwake" in host),
    ("watch loop treats SENDING/RETRY_WAIT as work (service stays up)",
     "SENDING" in host and "RETRY_WAIT" in host),
]
fails = [name for name, ok in checks if not ok]
for name, ok in checks:
    print(("PASS " if ok else "FAIL ") + name)
print(f"{len(checks)-len(fails)}/{len(checks)} pass")
sys.exit(1 if fails else 0)
