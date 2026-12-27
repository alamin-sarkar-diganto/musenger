# Musenger v0.2.3 — Reply pipeline
Login worked (v0.2.2) but replies never arrived: messages only queued locally.
Concept from MusePrime broadcast (own code, no copy): find composer
(textarea/contenteditable), native value setter + InputEvents, send
button/Enter submit, read reply from DOM.
Pipeline: user taps Send (confirmation) -> mention router queues per agent
-> hidden WebView on agent MULTI_PROFILE session loads muse.ai, injects
text, submits -> polls DOM for new stable text (baseline diff, stop-button
streaming check) -> posts reply into unified thread as that agent.
States: QUEUED / SENDING / SENT_WAITING_REPLY / REPLIED / FAILED:reason /
UNKNOWN (timeout). Shown under own bubble per agent. No fake receipts.
Ceiling: DOM automation — Muse page structure change/bot-check can break
composer/send/reply detection; then FAILED/UNKNOWN shown honestly, check
agent session manually. Phone proof required.
