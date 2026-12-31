#!/usr/bin/env python3
"""v0.4.1 group-settings crash regression.

SettingRow(icon,title,subtitle,onClick,trailing): a trailing lambda binds to
`trailing` (@Composable, runs during composition), NOT onClick. The invite row
used `) { inviting = true }`, writing state during composition -> sheet
auto-open/reopen loop -> crash in Group Info. Fix must pass onClick explicitly.
"""
import pathlib, re, sys
src = pathlib.Path(__file__).parent.parent / "app/src/main/java/com/musenger/app/ui/screens/Group.kt"
text = src.read_text()
bad = re.search(r"Invite a guest.*?\)\s*\{\s*inviting = true\s*\}", text, re.S)
good = re.search(r"Invite a guest.*?onClick\s*=\s*\{\s*inviting = true\s*\}", text, re.S)
if bad and not good:
    print("FAIL: invite row trailing lambda writes state during composition")
    sys.exit(1)
assert good, "FAIL: invite row must use onClick = { inviting = true }"
print("PASS group_info_invite_regression")
