# Multi-Muse Hub — Blueprint v2 (Communication Only)

Status: **Redesign approval pending. No build started.**
Platform: **Android first.** Desktop later, only if ordered.
User order (2026-12-27): realtime communication system + pipeline in the same
pipeline; **the app's main job is communication, nothing else in the center.**
Concept inspired by MusePrime audit. **No code copied.** Clean-room own build.

## 1. Honest ceiling first

- This is a communication container around Muse accounts, not a new AI model
  and not a true server-side chat between accounts. Muse accounts do not
  natively message each other; the pipeline is the app routing the user's
  message to each account container and collecting replies into one thread.
- Muse login inside Android WebView may hit passkey / bot-check / cookie
  limits. Phase 0 must prove login + session persistence on the user's phone
  before full build.
- "Realtime" = live status in-app (sent → delivered → seen → replying →
  complete) with polling/observation of each container. It is not a
  guaranteed instant push channel from Muse; missed-reply detection and
  automatic retry are built in, and every state is shown honestly.
- Sending cannot be silent spam automation: the user composes and confirms
  each send. No bypassing Muse limits, no credential extraction.
- Compare/Notes/Broadcast-as-feature are removed from the center. Sending to
  the whole team is simply messaging the Team channel.

## 2. Why ours, not MusePrime

From source audit (`museprime-source-audit/MUSEPRIME_SOURCE_AUDIT.md`):

| MusePrime audit finding | Our rule |
|---|---|
| Telemetry ON by default | **Zero telemetry.** No analytics SDK, ever |
| Cookie import + cloud/WebDAV sync | **Local only.** No cookie import, no cloud sync |
| Build-time relay URL, unprovable | **No relay, no sync server** |
| GitHub auto-update + install permission | Manual update only, no install permission in v1 |
| Proxy/sing-box, computer-use, MCP, browser bridge | Small surface: communication pipeline only. Proxy optional, off by default |
| Camera / mic / local-network permissions | v1: **INTERNET only** (plus notifications if ordered) |

## 3. Members

Pre-seeded slots, editable name/role/color:

1. **Rem** — Lead
2. **Mikasa** — Senior Dev
3. **Yor** — Design
4. **Anya** — QA / Audit

Each member = isolated account container: own cookies, cache, storage,
optional proxy. Live status per member: Online / Working / Typing / Idle /
Offline, plus last reply time. Add/remove member allowed.

## 4. Screens (English labels, simple)

Bottom nav: **Live · Team · Pipeline** (+ Settings from top bar)

- **Live (home):** one team thread. Member status strip on top, messages
  from You / Rem / Mikasa / Yor / Anya in time order, per-message state
  (Delivered to 4, Seen, Read · replying, Typing...), composer
  "Message the team". This is the center of the app.
- **Team:** member list with role + live status, Team channel entry
  (everyone receives, replies in one thread), tap a member for a direct
  thread, composer "Message one member".
- **Pipeline:** message flow board — Sent → Delivered → Seen → Replying →
  Complete, who has seen/replied, queue state ("Queue clear", automatic
  retry, missed-reply warning). Nothing else on this screen.
- **Member thread:** direct conversation with one account container,
  account name + status in top bar, switcher, reload, clear session
  (with confirm).
- **Settings:** members, proxy per member (optional, off default), app
  lock (PIN/biometric), encrypted backup export/import (user-held file),
  about. No telemetry toggle — there is no telemetry.

Removed from v1 center: Broadcast screen, Compare, Notes, templates,
prompt studio. If ever wanted, they return only on explicit order.

## 5. Pipeline rules

- One message → route to selected members (default: whole team) →
  per-member delivery state tracked independently.
- Replies land back in the same thread, labelled by member + role.
- Queue: unsent/failed deliveries retry automatically with backoff;
  a member who never replies is flagged, never silently dropped.
- Order is preserved by timestamp; late replies append, never rewrite.
- All pipeline state is local. No server sees message content.

## 6. Security

- Cookies/sessions stay in app-private storage, encrypted at rest
  (Android Keystore-backed). Never exported in plain text.
- No password storage: login happens on Muse's own page inside container.
- App lock optional. Screenshot block optional toggle.
- Backup = user-exported encrypted file only. No server, no account with us.
- Permissions upfront, minimal: INTERNET. Anything else only when a
  feature needs it and user approves in settings.

## 7. Tech (Android first)

- Kotlin + Jetpack Compose, single Activity, package `com.diganto.musehub`
  (final name/package after user approval).
- WebView containers with per-member profiles; Room for threads/pipeline
  state; DataStore for settings; Keystore encryption for secrets.
- Same signing key as other apps, local build, emulator + phone test,
  crash handler, English labels, real vector icons only, no symbol-icons.
- Size target: small APK (<20MB), no bundled runtime.

## 8. Phases

- **Phase 0 — Proof:** two accounts logged in side by side on phone,
  sessions survive restart, one message routed to both, replies collected
  into one thread with honest states. If WebView login fails, stop and
  report options.
- **Phase 1 — MVP:** Live thread, Team, Pipeline, 4 containers, app lock.
- **Phase 2:** Direct threads polish, queue/retry hardening, missed-reply
  detection, notifications (only if ordered).
- **Phase 3:** Proxy per member, encrypted backup, A-Z audit.
- Desktop only after Android verdict + explicit order.

## 9. Design options v2 (approval needed)

All three show the same communication-only screens (Live · Team · Pipeline);
they differ in emphasis and skin:

- **A — Live Feed Dark:** feed first, clean minimal dark, orange accent.
  Matches locked SwiftForge v2 taste.
- **B — Chat Cards Light:** chat first, soft green light, rounded 28dp
  cards, house style.
- **C — Pipeline Board Warm:** flow first, warm dark, status at a glance.

Mockups: `design-a-live-feed-dark.png`, `design-b-chat-cards-light.png`,
`design-c-pipeline-board-warm.png`
(v1 mockups kept for reference: `design-a-clean-minimal-dark.png`,
`design-b-soft-green-light.png`, `design-c-warm-paper-dark.png`.)

**Next step: user picks A / B / C (or mix). No code before approval.**
