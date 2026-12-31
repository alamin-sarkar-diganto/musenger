#!/usr/bin/env python3
"""Turn-based group voice call: all member agents in roster with honest
availability, mic STT routes as group message, agent replies spoken via
TTS sequentially. NOT a real simultaneous Muse voice call (impossible via
WebView) and must say so in UI."""
import pathlib, sys
root = pathlib.Path(__file__).resolve().parent.parent
def read(p):
    f = root / p
    return f.read_text() if f.exists() else ""
call = read("app/src/main/java/com/musenger/app/ui/screens/GroupCall.kt")
nav = read("app/src/main/java/com/musenger/app/Nav.kt")
chat = read("app/src/main/java/com/musenger/app/ui/screens/Chat.kt")
manifest = read("app/src/main/AndroidManifest.xml")
checks = [
    ("call screen exists with SpeechRecognizer + TextToSpeech",
     "SpeechRecognizer" in call and "TextToSpeech" in call),
    ("transcript routes as group message", "Store.send(" in call),
    ("all member agents in roster, unavailable shown honestly",
     "memberIds" in call and "Unavailable" in call),
    ("mute + end controls", "Mute" in call and "End call" in call),
    ("honest turn-based label in UI", "Turn-based" in call),
    ("Nav route GroupCall", "GroupCall" in nav),
    ("chat header call button (group)", "GroupCall" in chat),
    ("RECORD_AUDIO permission + recognition queries",
     "RECORD_AUDIO" in manifest and "RecognitionService" in manifest),
]
fails = [n for n, ok in checks if not ok]
for n, ok in checks: print(("PASS " if ok else "FAIL ") + n)
print(f"{len(checks)-len(fails)}/{len(checks)} pass")
sys.exit(1 if fails else 0)
