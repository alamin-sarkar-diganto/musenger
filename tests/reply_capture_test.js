// Mirror of replyJs node selection (ReplyEngine.kt) — Rem short-reply case.
// Phone evidence 2026-12-28: sent "hi", Rem replied "hi jaan 🌸" in group
// chat, app stuck SENT_WAITING_REPLY; Mikasa "Hi beb 😏" arrived.
function norm(s){return (s||'').replace(/\s+/g,' ').trim();}
function hash(t){var h=0;for(var i=0;i<t.length;i++){h=((h<<5)-h+t.charCodeAt(i))|0;}return ''+h;}

function pickOld(nodes, snapSeen, sent){
  const sentNorm=norm(sent);
  const count={}; const isNew=nodes.map(n=>{const k=hash(n.role+'|'+n.text);count[k]=(count[k]||0)+1;return count[k]>(snapSeen[k]||0);});
  let sentIdx=-1;
  nodes.forEach((n,i)=>{ if(isNew[i]&&norm(n.text).indexOf(sentNorm.slice(0,40))>=0) sentIdx=i; });
  const fresh=nodes.filter((n,i)=>isNew[i]&&i>sentIdx&&n.role!=='user');
  const assistants=fresh.filter(n=>n.role==='assistant');
  const marked=nodes.some(n=>n.role==='assistant');
  const pick=(marked?assistants:fresh).slice(-1)[0];
  return pick?pick.text:'';
}
function pickNew(nodes, snapSeen, sent){
  const sentNorm=norm(sent);
  const count={}; const isNew=nodes.map(n=>{const k=hash(n.role+'|'+n.text);count[k]=(count[k]||0)+1;return count[k]>(snapSeen[k]||0);});
  let sentIdx=-1;
  nodes.forEach((n,i)=>{ if(norm(n.text)===sentNorm&&n.role!=='assistant') sentIdx=i; });
  if(sentIdx<0) nodes.forEach((n,i)=>{ if(n.role==='user'&&norm(n.text).indexOf(sentNorm.slice(0,40))>=0) sentIdx=i; });
  const fresh=nodes.filter((n,i)=>n.role!=='user'&&i>sentIdx&&(sentIdx>=0||isNew[i]));
  const assistants=fresh.filter(n=>n.role==='assistant');
  const marked=nodes.some(n=>n.role==='assistant');
  const pick=(marked?assistants:fresh).slice(-1)[0];
  return pick?pick.text:'';
}
function snap(nodes){const s={};nodes.forEach(n=>{const k=hash(n.role+'|'+n.text);s[k]=(s[k]||0)+1;});return s;}

const history=[{role:'user',text:'hey'},{role:'assistant',text:'hey beb 🌸'},
               {role:'user',text:'hi'},{role:'assistant',text:'hi jaan 🌸'}];
const seen=snap(history);
let ok=[];
const remNow=[...history,{role:'user',text:'hi'},{role:'assistant',text:'hi jaan 🌸'}];
ok.push(['old code reproduces Rem bug (empty)', pickOld(remNow,seen,'hi')==='']);
ok.push(['new code captures Rem short reply', pickNew(remNow,seen,'hi')==='hi jaan 🌸']);
// virtualised: old identical reply unmounted, only new copy in DOM
const virt=[{role:'user',text:'hey'},{role:'assistant',text:'hey beb 🌸'},
            {role:'user',text:'hi'},{role:'assistant',text:'hi jaan 🌸'}];
ok.push(['virtualised identical reply still captured', pickNew(virt,seen,'hi')==='hi jaan 🌸']);
// Mikasa case unchanged
const mik=[...history,{role:'user',text:'hi'},{role:'assistant',text:'Hi beb 😏'}];
ok.push(['Mikasa reply still captured', pickNew(mik,seen,'hi')==='Hi beb 😏']);
// no reply yet: nothing after sent message -> empty, no history leak
const waiting=[...history,{role:'user',text:'hi'}];
ok.push(['waiting: no history leak', pickNew(waiting,seen,'hi')==='']);
// long sent text, reply contains its start
const long=[...history,{role:'user',text:'architecture ki hobe bolo'},{role:'assistant',text:'architecture MVVM hobe'}];
ok.push(['long sent, reply prefix overlap', pickNew(long,seen,'architecture ki hobe bolo')==='architecture MVVM hobe']);
let fail=0; ok.forEach(([n,p])=>{console.log((p?'PASS':'FAIL')+' '+n); if(!p)fail++;});
console.log(ok.length-fail+'/'+ok.length);
process.exit(fail?1:0);
