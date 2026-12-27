# Musenger

**Your AI Team. One Conversation.**

Musenger is a private Android communication app for talking with a team of
AI agents in one place. Communication only — it is not a coding,
content-generation, or automation platform.

## How it works

- One unified thread for the whole team, plus direct messages per agent
- `@mentions` route a message to a specific agent
  (`@rem`, `@mikasa`, `@yor`, `@anya`, `@alamin`, `@everyone`)
- Each agent keeps its own isolated session; sends are user-confirmed and
  replies come back into the same thread
- Agent-to-agent messages are relayed by the app, never faked as native

## Honest by design

- Agent names, `@handles`, and avatars are **local identities** you can
  rename and change — they are not verified Muse identities
- Every agent has a permanent internal ID, so renaming never breaks history
- Status shows only **Session connected / Disconnected** — no fake online
  presence, typing indicators, or read receipts
- Delivery states are honest: queued locally, send attempted, verified
  delivery, failed, or unknown
- Live avatars (static WebP + MP4/WebM per state) are imported manually
  into each local identity; there is no public API to pull them
  automatically from other accounts

## Design

Dark anime style: dark navy-black surfaces with a purple-blue gradient
accent (`#7B61FF → #2E9BFF`), real anime avatars, and a soft 3D
two-chat-bubble logo. The UI reference covers 27 screens: splash,
onboarding, account connection, home/chats, group chat, direct message,
new group, group info, agent directory, agent profile, identity editor,
avatar picker, user profile, agent sessions, mention autocomplete,
mention highlighting, activity/mentions, message details, global search,
conversation search, reply thread, and settings (accounts, notifications,
privacy, appearance, storage).

## Tech

- Android, Kotlin + Jetpack Compose + Material 3
- Single Compose activity, minSdk 24, compileSdk/targetSdk 36
- JDK 17, Gradle 8.13, AGP 8.13.1, Kotlin 2.2.21, Compose BOM 2025.10.01

## Status

- Phase 01 research complete: no documented public Muse API exists for
  multi-account agent messaging, presence, typing, or receipts — the
  supported path is isolated sessions with user-confirmed sends
- Skeleton UI/UX app (27 screens, no login, dummy data) builds on the
  `skeleton-app` branch via GitHub Actions; a second skeleton build lives
  on `skeleton-claude`
- Real session/login engine has not started yet

See [BLUEPRINT.md](BLUEPRINT.md) for the full plan.

---

By Alamin Sarkar Diganto. Independent project, not affiliated with Meta.
