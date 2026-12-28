# Musenger v0.2.6

Added: app lock (phone PIN/fingerprint), AES-GCM encrypted local store, backup export/import,
delete local data, local notifications with group mute, group edit and photo, avatar photos,
light/system theme, accent color, font size, chat density.
Leaving a group now keeps its message history.

Not done: file attachments (muse.ai upload cannot be tested here).
Limits: notifications only while the process is alive; backups are unencrypted and hold no photos or logins.

Verified: data layer and ReplyEngine against stubs and a fake chat page (run with Vault and Notify stubbed out).
Not verified: Gradle/APK build, any UI code, encryption, photos, lock, notifications, backup, a real phone.
