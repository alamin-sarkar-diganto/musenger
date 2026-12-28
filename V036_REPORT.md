# Musenger v0.3.6 (27): source only, NOT compiled, NOT phone-tested

No Android SDK or Google Maven in the build environment. Package, name and
versioning are set for an update over 0.3.5; sign with the same key (4ea678ff…cdc0).

## Changed
Engine
- Reply poll 500ms -> 300ms. Finished = 0.7s quiet after a stop button left,
  1.5s if none was seen, 25s if it never leaves. Send delays trimmed.
- Removed unreachable new-chat/rename code (about 290 lines). Group-only routing kept.
- Poll uses textContent for the stop button and title.
- Routing to other agents is immediate; only the on-screen bubble is paced
  (Pacer.kt: 0.45s lead, 1.1s between replies).

Chat
- Status text under bubbles removed. Ticks: clock = sending, one = some group
  chats accepted it, two = all did, red = failed (tap retries), info = unconfirmed.
- "Seen" avatars = agents whose group chat accepted your latest message.
  It means the page took the message, not that a model read it.
- Typing dots = app is waiting for that agent (or its paced bubble is next).
  An agent that answers IGNORE shows dots and then no bubble.
- New-bubble animation, typing animation, follow-scroll only when at the bottom.
- Long press: copy, reactions (local only, never sent), reply, thread, details.
- Day headers, grouped bubbles, single floating composer pill, dead attach button removed.
- 14 themes (6 new, with line wallpapers).
- Requests the panel's highest refresh rate (the system may refuse).
- English UI labels. Agent-to-agent prompts now ask for max 30 words.
  Your own messages are still sent verbatim, so no word limit is added to them.

## Tested here
- tests/page_scripts_test.js 14/14: the real injected scripts in jsdom (not muse.ai).
- tests/reply_capture_test.js 6/6, tests/engine_sim_test.py 12/12 (both are mirrors, not the Kotlin).
- Kotlin syntax parse: no new errors. A second read-through for compile errors found none.

## Not tested: check on the phone, in this order
1. Gradle build, then update install over 0.3.5.
2. "@rem hi": only Rem, reply captured, not truncated.
3. A long reply: full text (the shorter quiet window is the risk here).
4. Broadcast: replies arrive one by one; agent-to-agent continues; main chats untouched.
5. Ticks with one agent logged out; kill the app mid-send, reopen.
6. Long press, swipe reply, keyboard open while replies arrive, themes, smoothness.

Not redesigned: Home, Agents, Settings, login screens (labels only there).
