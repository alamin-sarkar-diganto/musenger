# Musenger v0.2.5 - bug fix

## Fixed
- Disconnect crash (deleteProfile on an in-use profile); data is now wiped instead.
- Session WebViews were never attached to the window; now attached under the UI.
- Reply reader: partial replies, repeated identical lines, lost baseline after reload.
- Send is confirmed by the composer clearing; no auto-resend after submit.
- Extra synthetic beforeinput could double the text in rich editors.
- Renderer crash no longer kills the app. In-flight tasks are recovered after restart.
- Login popup had zero size; system back now works inside the login page.
- Removed avatar persists; search covers all history; leaving a group cancels its queue.
- Reply without @mention to an agent's message goes to that agent only.
- Delivery details, activity tab, unread count, timestamps, storage figures.

## Verified
- data/ and model/ compile against hand-written Android stubs.
- ReplyEngine run against a fake chat page in Chromium (textarea and contenteditable).

## Not verified
- No Gradle / APK build (Android SDK unreachable). UI files are not type-checked.
- Not tested against real muse.ai or on a phone.

## Still not implemented
Notifications, app lock, encryption, export/backup, data delete, attachments, light theme/accent.
