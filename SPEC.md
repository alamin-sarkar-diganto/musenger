# SPEC — Musenger v0.4.1 guest web invite (phone is local host)

## Promise
The owner taps Invite in a group, copies one link, and his brother opens it
in any browser, types a name (no account, no login), sees that group's chat
live, and chats with the owner and the agents. The phone hosts everything:
chat state, history, and agent routing live in Musenger on the phone.

## Will not do
- No guest account/login; no agent credential/session/cookie ever leaves the phone.
- No chat storage on any server; no cloud account for owner or guest.
- Guest sees only the one shared group — never DMs, settings, or other groups.
- No fake presence: guest page shows host online only from a fresh encrypted
  host heartbeat; app shows guest connected only from a fresh guest heartbeat.
- Invite off/regenerate revokes the old link immediately (new room + key).

## Architecture (phone = host of record)
- Transport only: public MQTT broker over TLS (phone: MQTT/TLS 8883;
  browser: MQTT/WebSocket-TLS). Broker sees ciphertext + an unguessable
  room topic only. Nothing retained except an encrypted host-presence note.
  - Why not a true phone HTTP/WebSocket server + tunnel: same-WiFi-only
    without a tunnel; public tunnels need a third-party binary/account
    (cloudflared/ngrok) inside the APK — heavy, fragile, account-bound.
    MQTT relay gives anywhere-join with the phone still host of record.
  - Broker is replaceable transport; if it is down, guest shows
    "host unreachable" honestly and retries.
- Crypto: AES-256-GCM. Room id (128-bit) + key (256-bit) are generated on
  the phone and exist only in the link fragment (#...), which browsers
  never send to the page host. Wrong key = decrypt failure = no chat.
- Guest page: one static HTML file (GitHub Pages, existing public musenger
  repo), no build, no CDN dependency (own minimal MQTT client), name entry,
  history sync from host on join, live messages, typing indicator,
  honest connection states, reconnect with backoff.
- Host (Android): minimal MQTT 3.1.1 client over TLS socket (no new deps),
  invite state persisted locally (room/key/enabled/conversation), guest
  message -> Store as attributed guest message -> routed to agents like a
  user message (mention rules apply); owner/agent/guest messages in the
  shared group stream back to the guest; history (last 100) sent on join.
- Guest identity: senderId guest_<id>, display name from guest, origin
  GUEST. "off"/"cholo" flow commands stay owner-only.

## States (app invite sheet + guest page)
Loading/connecting, connected, host offline/unreachable, invite off/revoked,
empty chat, error with retry. English labels, existing dark-anime theme.

## Proof
- Protocol test: simulated host<->guest round-trip through the real broker
  with AES-GCM; wrong key must fail to decrypt.
- ux_check.py --json strict >= 90, warnings = fail; gate.py check, or
  GitHub Actions build if local Gradle is impossible (report exact numbers).
- APK: same package/name/signing cert, zipalign ok, resources.arsc stored.
- Guest page live URL verified loading + screenshot-checked.
- Phone behaviour honestly labelled phone-untested until owner confirms.

## Scope lock (user, 2026-12-31)
Guest invite is group-chat only: no DM access, no other chats, screens, or
settings for the guest. Host enforces isGroup before enabling/regenerating.

## Background run (user, 2026-12-31)
While the guest invite host or the group loop is active, a foreground
service (dataSync type, persistent honest notification, bounded partial
wake lock, START_STICKY restart recovery) keeps Musenger running in the
background. In-app battery-optimization exemption request (user consent).
Limits: OEM battery managers can still kill it; force-stop stops it;
service stops itself when no hosting/loop work remains.
