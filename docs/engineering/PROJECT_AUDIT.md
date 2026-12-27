# Musenger — Project Audit (M0)

Date: 2026-12-28 · Auditor: Rem (lead) · Baseline: Claude-built skeleton,
branch `skeleton-claude`, approved UI/UX frozen. Rem's skeleton on
`skeleton-app` is temp/backup only.

## Stack (verified from source, not assumed)

- Single-module Android app (`:app`), Kotlin + Jetpack Compose + Material 3
- AGP 8.13.1, Kotlin 2.2.21, Compose BOM 2025.10.01, activity-compose 1.11.0
- Gradle 8.13, JDK 17, compileSdk/targetSdk 36, minSdk 24, JVM target 17
- Version catalog `gradle/libs.versions.toml`; navigation-compose 2.9.5 is
  declared in the catalog but NOT used as a dependency
- No INTERNET permission, no network layer, no database, no tests
  (no `test/` or `androidTest/` source sets)
- `allowBackup=false`, single exported `MainActivity`, edge-to-edge dark theme

## Current architecture

```
MainActivity (single activity, edge-to-edge)
  App() — snackbar host, global dialog, BackHandler
  Route(Screen) — when() over sealed Screen (24 destinations)
Nav (object) — back stack (mutableStateList), toast, dialog state
ui/screens/ — Entry, Home, Group, Chat, Agents, Activity, Search, Settings
ui/components/Components.kt — shared composables
ui/theme/Theme.kt — dark navy-black, purple-blue gradient accent
data/DummyData.kt — Store object, in-memory mutableStateLists
model/Identity.kt — Identity, Session, Message, Conversation, Delivery
```

24 screens cover the 27-screen reference (mention autocomplete lives in the
chat composer; mention highlighting and message details are routes/dialogs).

## What actually works today

- Full navigation across all screens, back stack, tabs, search filtering
- Local identity model done right: permanent internal `id`, mentions stored
  as `<@internal_id>` so renames never rewrite history
- Honest `Delivery` enum: Queued locally / Send attempted / Verified
  delivery / Failed / Unknown — no fake receipts anywhere
- Session connected/disconnected state flips locally; sending appends to
  the in-memory store
- Builds green on GitHub Actions (`skeleton-claude` run 52162902131);
  APK re-signed locally with the owner's same signing key, fingerprint
  verified. Owner verdict: "Obsessed", Claude build chosen as main.

## What is missing (all of core engineering)

- No persistence: process death loses identities, messages, settings
- No authentication of any kind (user, Muse account, or session)
- No Muse integration, no agent runtime, no routing/pipeline execution —
  mentions are parsed for display only
- No background work, notifications, attachments, or storage management
  behind the settings UI (rows show dialogs/snackbars)
- Appearance settings show selection only; app stays dark
- Zero automated tests; build verification is CI compile + manual install

## Risks and constraints

1. **Muse account integration is the critical unknown** — see
   MUSE_INTEGRATION.md. No documented public API for personal Muse
   accounts was found. This gates Phases 3, 5, 8, 9.
2. `Store` singleton + global `Nav` object will not survive process death
   or scale to real async work; needs repository/ViewModel layer under
   the frozen UI (Phase 1 architecture).
3. material-icons-extended makes dexing heavy (first CI build OOM'd at
   512MB heap; fixed with larger heap). Consider trimming later.
4. Local Gradle daemon is broken on the lead's system (daemon
   communication failure + shared-cell RAM); GitHub Actions is the
   verified build path until fixed.
5. Both skeleton APKs share package `com.musenger.app`; installing one
   replaces the other. Merged/final build keeps the same package and
   signing key.

## Frozen (must remain visually unchanged)

All screens, navigation patterns, components, theme tokens
(dark navy-black, `#7B61FF → #2E9BFF` gradient), logo, avatars,
typography, spacing. UI code changes only to bind real state.

## Baseline verdict

Skeleton is a sound UI baseline with an honest identity/delivery model.
It is not a functional communication app yet. M0 gate: architecture +
Muse feasibility reviewed by Anya before any core implementation.
