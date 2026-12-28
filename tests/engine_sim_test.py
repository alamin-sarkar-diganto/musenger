# Mirror of ConversationEngine.kt pure logic (no JVM/kotlinc on this box).
# Validates routing/gate/dedupe rules; session delivery itself is DOM automation
# and can only be proven on the phone.
MAX_DEPTH,MAX_AUTO,MAX_PER,COOLDOWN,TTL=6,12,4,4000,600000
ME="user_01"; AGENTS=["agent_01","agent_02","agent_03","agent_04"]
def targets(sender,members,mentioned,everyone,replied=None):
    if sender==ME:
        if everyone: return members[:]
        if mentioned: return [x for x in mentioned if x in members]
        if replied in members: return [replied]
        return members[:]
    others=[x for x in members if x!=sender]
    named=[x for x in mentioned if x in others]
    return others if everyone else (named or others)
def gate(depth,auto,per,last,now,created,dup):
    if dup or depth>MAX_DEPTH or auto>=MAX_AUTO or per>=MAX_PER or now-created>TTL: return "IGNORE"
    if last and now-last<COOLDOWN: return "WAIT"
    return "RESPOND"
def is_ignore(t): return t.strip().strip(".! ").upper() in ("IGNORE","WAIT","[IGNORE]","[WAIT]")
ok=[]
# A mention only Rem
ok.append(("A mention", targets(ME,AGENTS,{"agent_01"},False)==["agent_01"]))
# B broadcast all
ok.append(("B broadcast", targets(ME,AGENTS,set(),False)==AGENTS))
# C agent interaction chain, never self
ok.append(("C Rem->others", targets("agent_01",AGENTS,set(),False)==AGENTS[1:]))
ok.append(("C Mikasa->others", "agent_02" not in targets("agent_02",AGENTS,set(),False)))
# D disagreement mention targets Rem only
ok.append(("D agent mention", targets("agent_02",AGENTS,{"agent_01"},False)==["agent_01"]))
# E loop: depth cap + self excluded
ok.append(("E depth cap", gate(7,0,0,0,1000,1000,False)=="IGNORE"))
ok.append(("E cooldown WAIT", gate(1,0,0,1000,2000,1000,False)=="WAIT"))
# F duplicate
ok.append(("F dedupe", gate(1,0,0,0,1000,1000,True)=="IGNORE"))
ok.append(("F ignore token", is_ignore("IGNORE") and is_ignore(" wait. ") and not is_ignore("I agree")))
# G failure isolation: one agent capped, others still respond
ok.append(("G isolation", gate(1,3,4,0,100000,1000,False)=="IGNORE" and gate(1,3,0,0,100000,1000,False)=="RESPOND"))
# H restart: QUEUED executions persist (Persistence.kt) + processAll on attach;
#    stale auto event dropped by TTL instead of duplicating
ok.append(("H TTL stale", gate(1,0,0,0,TTL+2000,1000,False)=="IGNORE"))
ok.append(("H cycle cap", gate(1,12,0,0,100000,1000,False)=="IGNORE"))
for name,passed in ok: print(("PASS " if passed else "FAIL ")+name)
assert all(p for _,p in ok), "FAILURES"
print(f"{len(ok)}/{len(ok)} pass")
