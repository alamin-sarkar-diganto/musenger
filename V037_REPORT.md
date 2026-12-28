# Musenger v0.3.7 (28): IGNORE and prompt leak fix

Source only. APK not built, not phone-tested. Same package and name; sign with the same key (4ea678ff…cdc0).

## Cause
1. IGNORE was dropped only when another agent's message triggered the reply. Replies to your own messages skipped the check.
2. The page scripts could not recognise the app's own echoed message ("You:[Musenger group] …") as ours, so it could be captured as the reply.

## Changes
- IGNORE (any case, punctuation, emoji, markdown, own-name label) is silent for every trigger. Checked at capture and again in
  addAgentReply, the only place a bubble is created, so Pacer and agent-to-agent routing never see it.
- WAIT stays silent only for agent-to-agent triggers, as before.
- Echo: "You:" nodes count as user messages; captured text is stripped of prompts and labels. A bare or cut-off echo is not a reply,
  so the app keeps waiting.
- Prompt is one line: "[Mikasa] text (reply max 30 words, or IGNORE)"; when mentioned, "(reply max 30 words)".
- Dedupe: same agent + same words in one cycle, or repeated within 10 min in agent-to-agent chat.
- IGNORE/prompt bubbles saved by older versions are hidden (chat, thread, quotes, activity, search, preview), not deleted,
  and are not forwarded after restart. A notification already posted is not recalled.

## Tested
- tests/ReplyFilterTest.kt 32/32 (real ConversationEngine.kt).
- Real DummyData.kt store flow with Android stubbed: IGNORE not published or routed, duplicate dropped, preview repaired.
- tests/page_scripts_test.js 16/16 (real injected scripts, fake DOM, not muse.ai); reply_capture_test.js 6/6, engine_sim_test.py 12/12 (mirrors).
- Not compiled: ReplyEngine.kt, Persistence.kt, UI files (no Android SDK).

## Phone check
1. Build, update install over 0.3.6.
2. Broadcast something only one agent should answer: one bubble, others show dots then nothing.
3. Let two agents chat: no "You:" or bracket prompt in any bubble or quote.
4. If an IGNORE still shows, long-press > copy it and send the exact text: the page is adding something to it.
