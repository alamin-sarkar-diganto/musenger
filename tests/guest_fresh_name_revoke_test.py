#!/usr/bin/env python3
"""v0.4.4: guest name fresh every visit; revoke -> URL changes, old dead."""
import pathlib, re, sys
root = pathlib.Path(__file__).parent.parent
html = (root/"docs/guest/index.html").read_text()
kt = (root/"app/src/main/java/com/musenger/app/data/GuestHost.kt").read_text()
checks = []
def chk(name, ok): checks.append((name, ok))
chk("name not read from localStorage", 'getItem("musenger_guest_name")' not in html)
chk("name not saved to localStorage", 'setItem("musenger_guest_name"' not in html)
chk("old saved name cleared", 'removeItem("musenger_guest_name")' in html)
chk("name field emptied+focused each load", '$("nameInput").value = ""' in html)
chk("no auto-join with remembered name", 'if (myName) { $("joinOverlay")' not in html)
chk("regenerate records revoked room", kt.count("lastRevokedRoom = room") >= 2)
chk("fresh room excludes revoked+current", "while (r == room || r == lastRevokedRoom)" in kt)
chk("enable uses freshRoom", "room = freshRoom()" in kt)
chk("disable clears room/key/link", "room = null; key = null" in kt and "inviteLink = null" in kt)
chk("revoked msg sent to old guest", kt.count('"revoked"') >= 2)
for n,ok in checks: print(("PASS " if ok else "FAIL ")+n)
print(f"{sum(ok for _,ok in checks)}/{len(checks)}")
sys.exit(0 if all(ok for _,ok in checks) else 1)
