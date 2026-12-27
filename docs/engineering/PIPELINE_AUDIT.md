# Musenger — Full Pipeline + Code Audit

Date: 2026-12-28 · Auditor: Rem · Trigger: owner phone test screenshots
Baseline: Claude skeleton (main) + Engine M1 (persistence, router, manual login)

## Pipeline traced end to end

Splash → Onboarding → Connect → Home → Chat send → mention encode →
router queue → Activity → Message Details → Agent Sessions → manual
email+code login (isolated WebView profile) → Connected mark → persistence
across restart.

## Findings

### P0 — fixed in this pass
1. Headings black on dark background everywhere (no content color set).
   Fix: Surface with white content color at app root.
2. Login WebView showed black page, no email field visible.
   Fix: load auth.muse.ai directly, mobile UA, wide viewport,
   third-party cookies. Needs owner retest on device.
3. "Connect account" button was fake (demo snackbar, went Home).
   Fix: opens Agent Sessions for manual login.
4. Demo conversations/messages shown as if real.
   Fix: seed removed, empty Team Core + DMs, store version 2 drops old
   demo data on upgrade.

### P1 — fixed in this pass
5. Activity feed was hardcoded fake events. Fix: real messages +
   queued executions, tap opens agent login.
6. Message Details showed fake "Verified delivery" for agent_01.
   Fix: state comes from real execution records, else Unknown.
7. Button text clipped ("Login hoyeche — Connected").
   Fix: shorter label.
8. Settings/Group/Chat copy still said "demo / in memory / no network".
   Fix: honest current-state copy (local persistence, network only in
   login session, not-yet features labelled as such).

### P2 — open, honest limitations
9. Queued tasks do not auto-send: user opens the agent session and
   sends/confirms manually. No reply capture yet.
10. Appearance theme/accent selection only; dark theme only.
11. Attachments, export/backup, app lock, group edit: not available yet,
    labelled in UI.
12. Persistence is plain JSON on device, not encrypted yet.
13. No automated tests; verification is CI build + owner device test.
14. WebView multi-profile isolation depends on device WebView version;
    fallback is shared profile (must verify on owner device: login as
    Mikasa, check Rem session still asks separate login).

## Verification status

- CI build: GitHub Actions on skeleton-claude (see task_state.json)
- Signing: same owner key, fingerprint verified before delivery
- Device: owner screenshots 2026-12-28 (pre-fix build); retest pending
