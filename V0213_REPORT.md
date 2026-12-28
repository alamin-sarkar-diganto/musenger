# Musenger v0.2.13 — existing "group" chat only + smoothness
Version 0.2.13 (15), com.musenger.app, Musenger, same signing.
User formation: "group" side chat already exists in every account. App opens
THAT chat from the chat list; it never creates a new chat and never sends to
main chat.
- Chat-list inspection: probe finds "group" row (first line exactly "group",
  preview/date lines ignored) and its href (incl. descendant anchor), navigates
  directly to href.
- Sidebar opened, chat list scrolled (virtualised rows) up to 8x re-probing.
- Saved/manual group URL and title=="group" still accepted (Mikasa path).
- Not found = FAILED [group-chat-list-e-pai-nai], no creation, no main fallback.
- Perf from v0.2.12 kept: reply poll 500ms/stable 2, JS textContent/no
  getComputedStyle, prewarm stagger, smaller hidden WebView.
Honest ceiling: DOM automation; if chat list doesn't render the group row,
honest fail. Phone test pending.
