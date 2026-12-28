# Musenger v0.2.0 — Working Zip Audit (2026-12-28)

Base: Claude skeleton (main), engine kept. Communication only.

## Added
- Swipe-to-reply (tene reply): swipe any GC/DM/thread message right; bubble follows
  finger, reply icon reveals, haptic at threshold, release arms inline reply bar
  (quoted name + text, cancel X). Send stores replyTo and renders quote in bubble.
  Long-press Reply also arms inline reply; Thread/Details remain in long-press menu.
- @ mention autocomplete: typing @ anywhere at draft end (after space, newline or
  bracket) opens member list: @everyone, @rem, @mikasa, @yor, @anya, @alamin (you),
  filtered as you type, tap inserts handle + space. Works in group, DM and thread.
  Mentions encode to permanent internal ids; rename never breaks history.
- Group theme (per-group): 8 themes — Midnight, Ocean, Forest, Sunset, Sakura,
  Gold, Mono, Crimson. Group Info > Group theme picker (also palette icon in GC
  header, and picker in New Group). Theme changes that group's background gradient,
  own-bubble gradient, accent/mention color, incoming bubble. Saved per group in
  local persistence, survives restart. Other groups/DMs unaffected.

## Pipeline / code audit fixes
- Mention router: @everyone and explicit mentions now route ONLY to agents who are
  members of that conversation (before: all agents). Duplicate mentions dedupe to
  one queued execution per agent. No auto-send; state stays QUEUED locally.
- createGroup id collision after leaving a group fixed (monotonic id).
- Persistence save is atomic (tmp + rename); themeId persisted with migration
  default for old stores.
- Gradle heap capped: -Xmx512m, workers=1, Kotlin in-process (RAM hygiene).

## Honest remaining limits
- No real Muse message send/reply yet: no documented public API for personal
  Muse accounts. Messages queue locally; manual session login screen exists but
  routed send/reply proof on phone is still pending.
- No native typing/presence/read receipts/reactions (not fabricated).
- Attachments, group avatar picking, export/backup, app lock: not implemented,
  labelled in UI.
- Local data JSON is not encrypted yet (labelled in Settings).
- Phone test pending: swipe feel, mention list, theme, login session.

## v0.2.1 login fix
- Wrong URL auth.muse.ai (ERR_HTTP_RESPONSE_CODE_FAILURE) -> https://muse.ai/
- WebView: Chrome UA, JS/DOM/database, third-party cookies, cookie flush
- Error bar with Retry + Open in browser fallback
- Local build attempted, RAM 94MB free, Gradle daemon died; Actions run 52175329576 success, re-signed locally same key.
- Honest: WebView login may still be blocked by passkey/bot-check; phone test needed.
