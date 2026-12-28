# Musenger v0.3.1 (22): source only, NOT compiled, NOT phone-tested

## Changed
- Picker: toolbar above the page (Close, Home, Back, Reload, Wide/Mobile view, Copy diagnostics), loading bar, error text, starts at Home, mobile view by default.
- Capture: only https://muse.ai/thread/<id>. Title "group" saves directly; any other title asks for confirmation. Clear now resets manual, saved and main URL.
- Never auto-renames a chat after a reply.
- Reply capture: no body-text fallback, only nodes newer than the pre-send snapshot, unmarked cards ignored when the page marks assistant messages, ~2.5 s stable window, partial replies not published.
- Retry only for FAILED. UNKNOWN is never resent.
- Lag: slower prewarm stagger, no DOM scan when a group URL is known, fewer innerText reads, message scan limited to the last 120 candidates.
- Version 0.3.1, code 22. Package and name unchanged.

## Checked
- JS page scripts in jsdom with made-up page fixtures: 9/9 pass. This is not the real muse.ai page.
- tests/engine_sim_test.py: 12/12 (Python mirror of the engine logic).

## Not checked
- Kotlin compile. Android SDK, Google Maven and Maven Central are blocked here; installing an npm Kotlin compiler was stopped by an automatic safety check.
- Anything on a phone.

## Open
- Real reply detection and sidebar auto-discovery need the diagnostics output.
- Lag target unmeasured. Short-reply rule is not added to user messages.
- No signing key in the source. Sign the CI APK with the existing key so it installs over v0.3.0.
