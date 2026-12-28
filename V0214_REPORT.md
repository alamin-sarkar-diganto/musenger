# Musenger v0.2.14 — visible group picker + sidebar root-cause fix
Version 0.2.14 (16), com.musenger.app, Musenger, same signing.

## Why only Mikasa worked
Mikasa has a saved/manual group URL, so her engine loads that chat directly
and never needs the chat list. Rem/Yor/Anya have no saved URL, so formation
must open the sidebar in the hidden 840px WebView and find the "group" row.
Bug: openSidebarJs returned 'already' when a new-chat/+ button was visible on
the main page, so the sidebar was never opened, the chat list never rendered,
and every search failed [group-chat-list-e-pai-nai]. Main chat was never sent
to (gate held), but nobody else could connect.

## Fix
- openSidebarJs: 'already' only when a group row or >=2 chat links are
  visible; otherwise it clicks the hamburger/sidebar toggle.
- Visible picker (reliable path): Agents > profile > "Group chat select
  koro" opens that agent's session full-size; user taps the existing "group"
  side chat once and taps "Ei chat tai group — Save". URL captured, stored
  as manual+saved+named (priority path, like Mikasa), engine prewarms it.
  Home/main/list pages rejected; known main URL rejected.
- Group-fail bubble/status now points to the picker.

## Honest ceiling
Auto formation is still DOM automation and may fail if muse.ai changes;
the picker needs one tap per agent once. Phone test pending.
