# Musenger v0.2.7 — Performance + UI polish

Version 0.2.7 (9), package `com.musenger.app`, app name Musenger, same signing key (update install).

## Why v0.2.6 felt huge slow / text delay
1. Four hidden session WebViews were attached **full-screen** under the UI, all booting
   muse.ai at once on attach, JS timers running forever, keep-alive page scan every 60s.
2. Every send/state change synchronously serialised + AES-encrypted + wrote the whole
   store on the **main thread**.
3. Typing recomposed the whole chat screen (draft state at screen level), every bubble
   re-ran mention regex + delivery-label filtering, swipe used an animation state.
4. Avatar `avatar_rem.webp` was 1600×1600 (959KB) decoded for 30–44dp circles;
   logo 512px, user photo 610px.
5. Debug build, no minify: full material-icons-extended dex.
6. Splash held returning users ~1.6s on every launch.

## Fixes
- Hidden WebViews: 540×960 render surface, staggered pre-warm (600ms + 900ms apart),
  idle sessions `onPause()` their JS timers, resumed instantly on send; keep-alive
  5 min, no periodic page scans. Pipeline delays trimmed (inject 120ms, confirm 350ms,
  composer poll 400ms, reply poll 650ms, ~3s stable-reply rule kept).
- Persistence: coalesced (350ms) background writer; JSON + encryption + file write off
  the main thread, only cheap list copies on the caller.
- Chat: draft state isolated in the composer section (keystroke ≠ list recompose),
  messages/labels via `derivedStateOf`, bubble body remembered, swipe drag read in the
  draw phase (`graphicsLayer`) with no animation recompose, no IntrinsicSize measures,
  LazyColumn content types.
- Images downscaled to 256px (avatar_rem 959KB → ~10KB); picked photos sampled-decode
  into an LruCache.
- Release build with R8 minify + resource shrinking (icons dex shrinks hard).
- Splash: returning users ~320ms straight to Home; long intro first-run only.
- Regexes and theme brushes cached; system-bar effect only on actual change.

## UI polish (premium dark anime, no slop)
- Default accent is now the chosen blue `#1677FF` (purple kept as an option),
  deep navy surfaces `#060A13 / #0A111F / #101A2C`, softer hairlines.
- Chat rows are clean transparent rows instead of stacked cards; avatar hairline rings.
- Bubbles: 20dp radius, incoming bubble hairline border, floating pill composer with
  disabled send state, top bar surface, bottom nav selected pill, segmented control
  in a pill track, solid buttons instead of gradient-everything.

## Honest ceiling
Reply speed still includes muse.ai page + model time; app-side forward is instant
when the session is warm. Phone smoothness verdict pending user test.
