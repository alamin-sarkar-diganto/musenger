# Musenger v0.2.4 — pipeline speed/reliability
Phone proof v0.2.3: sending huge time + failed.
Root causes: full muse.ai reload per message, composer wait 40s,
reply poll 225s, hidden WebView never laid out, no stage shown.
Fixes: warm WebView reuse (no reload if composer present), manual
1080x1920 layout, parallel per-agent (own WebView/queue each),
composer 12s max + login-expired fast fail, submit 350ms, reply
poll 1.2s/60s max stable-2, stage+elapsed in bubble
(start/loading/waiting composer/writing/submitting/waiting reply),
one auto-retry with reload, tap failed label to retry manually.
Ceiling: DOM automation; page/bot-check change can still break it.

Pre-warm: sessions loaded at start + 30s keepalive, warm inject instant (no composer check), submit 120ms, reply poll 400ms, stage ms in bubble + Logcat MusengerPipe.
