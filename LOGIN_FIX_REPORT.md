# Musenger login — MusePrime comparison + v0.2.2 fix

Date: 2026-12-28. MusePrime latest source inspected: commit 5f8b107
(shihabx01/museprime, Apache-2.0). Concept only; no code copied.

## How MusePrime handles Muse login (Android)
- Entry URL: https://muse.ai/ (providers/prime_hub). Never auth.muse.ai.
- Native Android WebView in a dedicated Activity (Tauri plugin), not a
  Compose AndroidView. Desktop uses Tauri WebView with per-account
  data_directory (Windows/Linux) or data_store_identifier UUID (macOS).
- Session isolation: Android WebView MULTI_PROFILE, one profile per
  account UUID, verified by reading profile name back; if unsupported,
  a legacy cookie-vault snapshot/switch fallback. Cookies accepted on
  that profile's CookieManager (setAcceptCookie + third-party true).
- UA: real device default UA sanitized (strip "; wv" and "Version/x").
  Desktop-mode toggle swaps to a desktop Chrome UA + 1280 viewport
  script; default for Muse is mobile UA.
- WebView settings: JS, DOM storage, database, multiple windows,
  JS-open-windows false, file access false, content access true,
  wide viewport + overview, mixed-content compatibility, zoom.
- Popup WebView in same profile for auth windows; Google OAuth is
  pushed to system browser / cookie import (policy), email/phone
  login stays in WebView.
- Proxy: per-account proxy via WebView PROXY_OVERRIDE feature
  (sing-box sidecar), timezone init script, document-start scripts
  for quota/identity probing (/api/auth/check, /api/profile).
- Identity detection is probed from page/API, not assumed.

## Musenger v0.2.1 failure (black blank)
1. Fabricated UA "Android 13 Chrome/131 Mobile" — mismatched device,
   can trigger bot/blank rendering. MusePrime never fabricates.
2. Cookies set on global CookieManager after setProfile — wrong
   manager for a MULTI_PROFILE WebView; session cookies may not
   persist/accept in the isolated profile.
3. setSupportMultipleWindows(false) + plain WebChromeClient — auth
   popup/redirect dead-ends blank.
4. No loading state, dark page background — slow JS-heavy page looks
   like a dead black screen; no URL/error visibility.
5. v0.2.0 also had wrong entry auth.muse.ai (fixed in v0.2.1).

## v0.2.2 fix (own implementation)
- Sanitized real default UA.
- Profile set first; cookies on profile CookieManager + flush.
- Multiple windows + popup WebView in same profile, close handling.
- White background, progress bar + current URL while loading,
  error note with Retry / open-in-browser fallback.
- Non-http(s) schemes leave WebView via intent instead of blanking.
- Zoom, mixed-content compatibility, file-access off.

## Honest ceiling
- WebView login can still hit passkey/bot-check; phone test required.
- No public Muse API: real send/reply pipeline still not proven.
- Build: RAM ~127MB free locally, Gradle would die; built via GitHub
  Actions (run on skeleton-claude), re-signed locally same key.
