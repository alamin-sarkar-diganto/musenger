# Musenger v0.2.15 — picker chat-list fix
Version 0.2.15 (17), com.musenger.app, Musenger, same signing.

## Root cause
- muse.ai/ is the MAIN chat. There is no chat-list route; the list lives
  in the sidebar. Picker "Chat list / Home" just reloaded main chat, so
  the list never appeared (user screenshot).
- Side chats are muse.ai/thread/<id> (new: /thread/new), but probeJs /
  openSidebarJs chat-link regex only matched /chat|/chats|/side-chat|/c,
  never /thread — so chatLinks was always 0 and auto formation could not
  prove the sidebar open. Mikasa worked only via her saved URL.

## Fix
- ReplyEngine: /thread added to chat-link regexes; /thread/new first in
  new-chat candidates; isConcreteChat rejects /thread, /thread/new etc.
- Picker: scans page DOM every 1.2s for a[href] /thread/<id> links
  (hidden sidebar included), shows them as a native list in Musenger,
  auto-opens the one titled exactly "group", user taps Save once.
- "Chat list kholo" reloads home and clicks the sidebar toggle in-page
  (also auto after home load) so links render into the DOM.
- Save still rejects home/list/main URLs; main-chat fallback none.

## Honest ceiling
DOM automation; if muse.ai renders no /thread/ links until sidebar is
visibly opened and the toggle click is swallowed, list stays empty and
scan note says so. Phone test pending.
