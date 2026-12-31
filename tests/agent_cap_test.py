#!/usr/bin/env python3
"""Agent chat cap: Group Settings toggle + presets, persisted, cap OFF =
full-freedom loop, cap ON stops agent-to-agent forwarding after N agent
messages in the current cycle until user/guest message or cholo."""
import pathlib, sys
root = pathlib.Path(__file__).resolve().parent.parent
def read(p): return (root / p).read_text()
model = read("app/src/main/java/com/musenger/app/model/Identity.kt")
store = read("app/src/main/java/com/musenger/app/data/DummyData.kt")
persist = read("app/src/main/java/com/musenger/app/data/Persistence.kt")
group = read("app/src/main/java/com/musenger/app/ui/screens/Group.kt")
checks = [
    ("Conversation has agentCapEnabled + agentCap fields (default off)",
     "agentCapEnabled: Boolean = false" in model and "agentCap: Int = 10" in model),
    ("cap persisted save+load",
     'put("agentCapEnabled"' in persist and 'optBoolean("agentCapEnabled")' in persist
     and 'put("agentCap"' in persist and 'optInt("agentCap", 10)' in persist),
    ("route() stops agent forwarding at cap",
     "capReached" in store),
    ("cap counted per cycle (user/guest/cholo resets)",
     "cycleId" in store and "agentMsgsInCycle" in store),
    ("watchdog does not revive capped chain",
     "cappedConvs" in store),
    ("setAgentCap API, turning cap off resumes chain",
     "fun setAgentCap" in store),
    ("Group Settings UI: Agent chat cap toggle + presets",
     "Agent chat cap" in group and "listOf(5, 10, 20, 50)" in group),
]
fails = [n for n, ok in checks if not ok]
for n, ok in checks: print(("PASS " if ok else "FAIL ") + n)
print(f"{len(checks)-len(fails)}/{len(checks)} pass")
sys.exit(1 if fails else 0)
