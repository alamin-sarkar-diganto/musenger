# Musenger — Architecture (M0)

Date: 2026-12-28 · Architect: Rem · Status: awaiting Anya review + M0 gate
UI/UX frozen. Business logic lives below the UI; screens bind to state.

## Layers

```
Presentation (frozen Compose screens/components)
  → Application State (ViewModels / state holders, Nav)
    → Domain (registry, router, pipeline, lifecycle — pure Kotlin)
      → Core Services (messaging, execution, events, background)
        → Integration / Persistence (adapters, Room, DataStore, Keystore)
```

## Modules (logical, single Gradle module until size forces split)

| # | Module | Owns | Depends on |
|---|--------|------|------------|
| 1 | AppCore | DI wiring, app lifecycle | — |
| 2 | Auth | Musenger user session (local-first; provider TBD) | Security |
| 3 | Accounts | Muse account records, connection refs | Auth, Security |
| 4 | MuseIntegration | Adapter interface + implementations (Model API first) | Security |
| 5 | AgentRegistry | Local identities, handles, CRUD, uniqueness | Persistence |
| 6 | AgentRuntime | Lifecycle state machine, execution requests | Integration, Events |
| 7 | ConnectionManager | Session connected/disconnected truth | Integration |
| 8 | Messaging | Conversations, messages, delivery states | Persistence, Events |
| 9 | Router | Mention parsing/resolution, dispatch decisions | Registry, Runtime |
| 10 | Pipeline | Bounded queue, execution states, retry/timeout/cancel | Runtime, Messaging, Events |
| 11 | Conversations | Thread/history queries for UI | Messaging |
| 12 | Persistence | Room DB, migrations, DataStore settings | Security |
| 13 | Events | Typed event bus (sealed events, ordered) | — |
| 14 | Background | WorkManager recovery, notifications | Pipeline, Persistence |
| 15 | Security | Keystore-backed secrets, data isolation, redaction | — |
| 16 | Diagnostics | Structured logs (no secrets), health state | Events |

Ownership: Mikasa — 1,2,5,12,14,15 core; Yor — 4,7,9,10 integration;
Rem — architecture, 6,8,11,13,16, integration reviews; Anya — independent
QA/security review of every module before gate pass.

## Key contracts

```kotlin
interface MuseIntegrationRepository {
    suspend fun connect(accountId: String): Result<ConnectionState>
    suspend fun disconnect(accountId: String)
    fun execute(request: ExecutionRequest): Flow<ExecutionEvent>
}
interface AgentRegistry {
    fun identities(): Flow<List<Identity>>
    suspend fun upsert(identity: Identity): Result<Unit> // handle uniqueness
    suspend fun resolveHandle(handle: String): Identity?
}
interface MessageRouter {
    suspend fun route(message: Message): RoutingDecision
}
```

Identity rules (already in skeleton, kept): permanent internal ID,
mentions stored as `<@internal_id>`, handles normalized lowercase,
`@everyone` reserved, duplicate handles rejected.

## Flows

- **Auth**: Musenger user auth ≠ Muse account auth ≠ local identity ≠
  runtime session. Four separate concepts, four separate stores.
- **Agent lifecycle**: CREATED → CONFIGURED → DISCONNECTED → CONNECTING →
  CONNECTED ⇄ IDLE/BUSY → ERROR/DISABLED. Invalid transitions rejected.
  UI shows only Session connected / Disconnected (honest subset).
- **Routing**: parse mentions → resolve IDs → validate connection/runtime
  → build context → dispatch → track execution → publish events.
  Unknown handle = visible error, never silent drop.
- **Pipeline**: QUEUED → DISPATCHED → RUNNING → STREAMING → COMPLETED /
  FAILED / CANCELLED / TIMEOUT. Bounded queue, bounded concurrency,
  exponential backoff with jitter, idempotency keys, persisted state for
  process-death recovery.
- **Agent-to-agent**: app-orchestrated relay only, parent task IDs,
  max depth + loop prevention. Never claimed as native Muse messaging.
- **Failure recovery**: persisted queue + execution state; on restart,
  RUNNING → requeue or FAILED(unknown) honestly, never fake-delivered.

## Decisions (ADRs to record at gate)

- ADR-001: Layered architecture under frozen UI; no UI redesign.
- ADR-002: Adapter-based integration; Model API adapter first
  (pending Alamin gate decision, see MUSE_INTEGRATION.md).
- ADR-003: Local-first persistence (Room + DataStore), no remote
  backend without documented need + approval.
- ADR-004: Honest states only — no fake presence/typing/receipts/login.

## Implementation order (dependency-first, phase-gated)

M0 audit/architecture/feasibility → M1 persistence + registry →
M2 messaging + router → M3 pipeline + runtime (stub adapter) →
M4 integration adapter (per gate decision) → M5 orchestration →
M6 background/recovery → M7 UI binding + security audit + release prep.
Each milestone: implementation → self-test → Anya independent review →
targeted fixes (max 2 cycles) → Rem integration approval.
