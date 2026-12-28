# Musenger v0.3.8 — continue mode
User rule: "cholo" bolle agent chat cholte thakbe, "off" bolle thambe.
- flowCommand: whole message (<=3 words, mentions/punct ignored) cholo/choluk/continue/resume = CONTINUE; off/stop/tham/bondho = STOP. Normal sentences unaffected.
- CONTINUE: per-conversation continue mode persisted; gate caps depth 6->200, auto/cycle 12->600, per-agent 4->200 (safety cap still exists). Resumes halted/capped chain by re-routing last agent message as fresh cycle (IGNORED rows cleared, cooldown cleared); if none, "cholo" delivered normally.
- STOP: persisted stopped state; queued agent-triggered work dropped (IGNORED:stopped); agent replies still publish but are not forwarded until "cholo". User messages still delivered.
- Version 0.3.8 (29), same package/name/signing.
- Actions run 42 failed (2m11s), retriggering build.
