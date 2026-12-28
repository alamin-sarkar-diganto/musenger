# Musenger v0.3.5 — Rem short-reply capture fix

Phone evidence 2026-12-28: "hi" sent to group, Rem replied "hi jaan 🌸"
in her group chat, app stuck "sent, reply ashtese…"; Mikasa's
"Hi beb 😏" arrived. Yor/Anya still group-select pending (user side).

Root cause (ReplyEngine.replyJs): sent message located by substring
match `nodeText.indexOf(sent.slice(0,40))`. Short sent text "hi" also
matches inside the short reply "hi jaan", so sentIdx landed on the
reply node itself and `i > sentIdx` excluded it on every poll until
the 3-minute UNKNOWN. Mikasa escaped only by capital "Hi".

Fix (replyJs only):
- Sent node = exact text match (non-assistant), else user-role node
  containing the sent text. Assistant nodes never count as sent.
- Nodes after the sent message are fresh by position, so an identical
  short reply already in history is captured even when virtualisation
  unmounts the old copy and the snapshot hash count does not rise.
- Without a located sent node, pre-send snapshot newness still guards
  against history. No body fallback, labels stripped, cap unchanged.

Tests: tests/reply_capture_test.js 6/6 (old algorithm reproduces the
Rem bug; new captures Rem/Mikasa/virtualised, no history leak);
engine_sim_test.py 12/12.

Verify: pending build — package com.musenger.app, name Musenger,
version 0.3.5 (26), same signing 4ea678ff…cdc0 update install.
Honest: phone-untested until install + @rem "hi" test.
