# Musenger v0.2.9 — group formation strict gate fix

Version 0.2.9 (11), package `com.musenger.app`, app name Musenger, same signing key.

## Why v0.2.8 sent to main chat (root cause)
1. Rename-fail path marked the agent "group ready" (`rootGroupReady`) on
   whatever page was open. If the new-chat click did not navigate (sidebar
   collapsed at 540px WebView width, control hidden), inject happened in the
   main chat.
2. That path also saved the current URL as the group URL — so the MAIN chat
   URL got stored as "group", and later sends passed the gate into main chat.
3. Submit/reply capture saved the current URL unconditionally, re-poisoning it.
4. Group-link detection required exact text "group"; sidebar variants missed.

## Fix
- `rootGroupReady` bypass removed. Inject hard-gated on `verifiedGroup`.
- Proof required: title == "group" on a concrete chat, saved verified group
  URL, or a new-chat click that provably navigated away from the pre-click
  page (URL change to a concrete chat, or fresh empty composer). No proof =
  honest FAILED with reason code in the bubble, never main chat.
- Poisoned v0.2.8 saved URLs: unnamed saved group URL cleared once on
  v0.2.9 (migration), known main-chat URL recorded and never saved/injected.
- URL capture after submit/reply only when verifiedGroup.
- Sidebar: hamburger opened before looking for group link / new-chat;
  WebView widened 540px -> 1080px so page controls render.
- Group-link matching broadened (text/aria/title "group" variants).
- Rename verified by re-probing title before marking named.
- Stage log: bubble shows group step + reason (`group: sidebar khultese`,
  `group fail [new-chat-no-change] ...`); Agents screen shows per-agent
  group status; Logcat `MusengerPipe` group-status lines.

## Honest ceiling
DOM automation on muse.ai; if new-chat/sidebar controls are not in the DOM,
formation fails honestly with the reason shown and nothing is sent to main
chat. Phone test pending: login each account, check Agents > Group chat
status, send @mention, confirm "group" side chat receives it and main chat
is untouched.

## v0.2.10 — reply scrape + lag fix
- Bug: reply detection diffed whole-page lines against a submit-time snapshot;
  history rendered later leaked in as one huge bubble with
  "Assistant message"/"User message" labels.
- Fix: pre-send message-node snapshot (hash set); reply = only the new
  assistant node after our sent message; labels stripped in JS and Kotlin;
  cap 2000 chars; fallback only lines after the sent text, never history.
- Group-only: reply poll aborts UNKNOWN if the page leaves the saved group
  chat instead of scraping wherever it landed.
- Lag: no whole-body innerText line counting; textContent probes (no forced
  layout); poll 650ms -> 900ms with 3-poll stability; hidden WebView
  1080x1440 -> 900x1200.
