# ANSWERS — guest web invite (2026-12-31)

- User approved plan ("Ofc"): brother/friend joins the Musenger group
  conversation from a web link, sees the chat, and can chat.
- Guest: NO account, NO login. Guest only enters a display name.
- Agents stay logged in on the user's phone only. Guest never gets agent
  credentials, sessions, cookies, or any other conversation.
- "Amr phn hobe local host": the phone is the host of record. Musenger on
  the phone owns chat state and agent routing. Any external relay is only
  encrypted transport/signaling — no cloud account, no chat storage on a
  server. The guest web page is just a client.
- Host phone/app must be online for the guest to see/chat (disclosed,
  accepted). Link is the secret. Invite must be revocable (off/regenerate).
- Existing loop/login/picker code must not break; targeted additions only.
- Same package (com.musenger.app), same name (Musenger), same signing key.
- GitHub Actions build previously approved for Musenger (local RAM low).
- Scope: "just group chat invite only" — no DM/other chats/screens/settings for guest.
- Background: "Musenger er bg run on koro jate bg tew kisu kkhon rakhle kill na hoy" — foreground service while hosting/loop active; OEM/force-stop limits disclosed.
