# Musenger v0.2.11 — group manual URL + new-chat detection

Version 0.2.11 (13), package com.musenger.app, name Musenger, same signing.

## Problem (v0.2.10 phone test)
Only Mikasa replied; Rem/Yor/Anya: group fail [new-chat-no-change].
Likely: muse.ai new chat is SPA — fresh empty composer at same URL, no
navigation, so strict gate rejected it (correctly refusing main chat).

## Fix
1. Manual group URL per agent: Agents > profile > Group chat URL.
   User opens/creates "group" side chat in that account on muse.ai, copies
   URL, pastes. Validated muse.ai concrete chat, main-chat URL rejected.
   Manual URL has priority in prewarm/idle/job, never auto-forgotten,
   load failure = honest FAILED [manual-url-khule-nai], no main fallback.
2. Fresh-chat proof: after new-chat click, empty composer + title
   "new chat"/untitled, or history chars collapsed (<1/3), counts as
   dedicated chat even at same URL; rename then attempted, concrete URL
   captured after first send.
3. Broader new-chat detection: href /new, "+" text, icon-only plus button
   top/sidebar; real pointer/mouse click sequence for sidebar/group/new.
4. verifyCreate waits longer (5 probes); failure bubble now tells user to
   paste group URL in Agents profile.

## Honest ceiling
DOM automation; if muse.ai controls absent, auto formation still fails
honestly — manual URL is the reliable path. Phone test pending.
