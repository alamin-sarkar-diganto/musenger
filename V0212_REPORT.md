# Musenger v0.2.12 — only-Mikasa deep fix + smoothness
Version 0.2.12 (14), com.musenger.app, Musenger, same signing.
## Group auto-create alternative
- Chat-list DOM inspection: probe finds "group" chat link href + chat link count; navigates directly to href (clicks were swallowed by SPA).
- New-chat anchor href -> direct loadUrl instead of click.
- Direct URL pattern discovery: learns path prefix from a WORKING saved group URL (Mikasa) at runtime, tries prefix/new then /chat/new, /chats/new, /side-chat/new, /side-chats/new, /new. Candidate accepted only with fresh-chat proof (empty composer, low history, not main); rename then attempted. No main-chat fallback.
## Perf / smoothness
- Reply poll 900->500ms, stable 3->2 (~1s after reply settles, was ~2.7s).
- JS shown() no getComputedStyle; msgNodes/nodeText textContent not innerText (no forced layout per poll).
- Prewarm stagger 600+900i -> 1500+2000i; hidden WebView 900x1200 -> 840x1050.
## Honest ceiling
DOM automation; if muse.ai has no group link and direct URLs don't create a fresh chat, honest FAILED with manual-URL instruction, never main chat. Phone test pending.
