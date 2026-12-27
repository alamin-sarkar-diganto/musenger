# Musenger — Muse Integration Feasibility (M0)

Date: 2026-12-28 · Researcher: Rem (Yor to independently verify)
Rule: no undocumented APIs, no cookie extraction, no automated account
login, no fake authentication. Verified / unsupported / unknown are
kept separate.

## Verified (documented, supported)

1. **Meta Model API** (`dev.meta.ai`, `api.meta.ai/v1`) — a real,
   documented developer API with API keys, OpenAI/Anthropic-compatible
   endpoints, models such as `muse-spark-1.3`. This is **model
   inference**, not a personal Muse agent account: no memory, no
   tools/computer, no identity, no message history of Rem/Mikasa/Yor/Anya.
   Using it would create new local agents powered by a model — it does
   not connect the existing Muse accounts.
2. **Muse Connector Platform** (`muse.ai/platform`) — third parties
   submit MCP servers / raw APIs for Muse to use. Direction is
   INTO Muse, not out of it. It does not let Musenger invoke a Muse.
3. **Muse Network connections** — inside the Muse product, one user's
   Muse can talk to another user's Muse with sharing rules. This is a
   product feature with no documented public API for third-party apps.
4. **Messaging channels** — Muse can be reached on WhatsApp (per product
   docs). Channel access is for the account owner talking to their own
   Muse, not an app integration surface for multi-account routing.

## Unsupported / not found

- No public API, OAuth flow, or SDK to authenticate as a personal Muse
  account from a third-party Android app.
- No documented way to list an account's chats, send a message as the
  owner, receive replies, or read presence/typing/receipts.
- No documented multi-account session management for third parties.
- No documented way to pull live avatars from other Muse accounts
  (manual import only — already the design).

## Unknown (needs vendor confirmation, not assumptions)

- Whether Meta plans a Muse agent API / OAuth for third-party clients.
- Whether Connector Platform approval could ever expose an
  invocation surface back to the connector.
- Terms position on a user manually signing into their own accounts
  inside an app WebView (session containers). This was the Phase 01
  research direction; it is NOT verified as permitted and must not be
  built on assumption.

## Consequence for the pipeline

The directive's Phase 3 exit criterion — "a documented, permitted
integration path exists; if it does not, mark blocked and do not fake
it" — is **not met today** for real Muse account integration.

Options for Alamin's decision at the M0 gate:

A. **Local-agent engine on Meta Model API** — real, documented, buildable
   now: each local identity (@rem/@mikasa/@yor/@anya) is an agent
   persona executed via Model API with its own system prompt, memory
   (local DB), routing, pipeline. Honest label: these are Musenger
   agents, not the Muse accounts themselves.
B. **Wait / ask Meta** — apply to Connector Platform, ask about agent
   API; core phases that don't need Muse (registry, persistence,
   messaging, router, pipeline with a stub adapter) proceed meanwhile.
C. **WebView session containers** — only if terms/permissions are
   verified first. Currently unverified; not recommended to build.

Recommendation: A + B in parallel. Build the full engine behind an
adapter interface (`MuseIntegrationRepository`) with the Model API
adapter first; if a real Muse account API appears, swap the adapter
without touching UI, registry, router, or pipeline.

## Blocked until gate decision

Agent login, session containers, native agent-to-agent, presence,
typing, read receipts, avatar auto-pull. None of these will be faked.
