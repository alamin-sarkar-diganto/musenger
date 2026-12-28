# Musenger v0.2.8 — "group" side chat per account (+ v0.2.7 perf/UI)

Version 0.2.8 (10), package `com.musenger.app`, app name Musenger, same signing key.

## Formation implemented
- Every connected account (agent session) gets its own side chat named exactly
  **"group"**. Musenger conversation runs there, not in the account's main chat.
- On login/session pre-warm: find an existing "group" chat in the session, or
  create a new chat and rename it to "group" (rename input / menu item /
  editable title / header overflow, retried while menus render).
- The group chat URL is saved per account+session slot
  (`musenger_group_chat` prefs). Later messages load that exact chat first.
- Send gate: inject happens only when the session is sitting in the saved
  group chat, a chat titled "group", or a freshly created dedicated chat.
  If the group chat cannot be found/created, the job fails honestly with
  "group chat khula gelo na, main chat e pathai nai" — **no main-chat fallback**.
- First send from a fresh chat captures its concrete URL after submit, so the
  same chat is reused afterwards. Rename is retried after the first reply if
  the rename UI was not found before sending.
- Clearing a session forgets its saved group chat.

## Honest ceiling (DOM automation)
- No public Muse API exists for creating/renaming chats; this is DOM
  automation on muse.ai. If the page has no discoverable New-chat or rename
  control (layout change / bot check), creation or rename can fail. In that
  case messages are **not** sent to main chat; the bubble shows the failure,
  or the dedicated-but-unnamed chat is used and rename retried.
- Sidebar "group" detection needs the chat list rendered in the session page.
- Phone test pending: login each account, check a "group" side chat appears,
  send @mention, confirm reply comes from that chat and main chat is untouched.

## Also includes v0.2.7
Performance smoothing (small paused hidden WebViews, staggered pre-warm,
background persistence, typing-isolated composer, draw-phase swipe, 256px
avatars, R8 release build, fast returning splash) and premium dark-anime UI
polish (blue #1677FF accent, deep navy, clean rows, floating composer).
See V027_PERF_UI_REPORT.md.
