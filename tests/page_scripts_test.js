// Runs the real page scripts out of ReplyEngine.kt in a fake DOM.
// Needs: npm i jsdom@24. Run: node tests/page_scripts_test.js app/src/main/java/com/musenger/app/data/ReplyEngine.kt
const fs=require('fs'),{JSDOM}=require('jsdom');
const src=fs.readFileSync(process.argv[2],'utf8');
const block=n=>{const m=src.match(new RegExp('(?:val|fun) '+n+'\\b[^\\n]*?= """\\n([\\s\\S]*?)\\n    """'));if(!m)throw n;return m[1];};
const find=block('findJs');
const make=(n,v={})=>block(n).replace('$findJs',()=>find).replace('${JSONObject.quote(text)}',()=>JSON.stringify(v.text)).replace('${JSONObject.quote(sent)}',()=>JSON.stringify(v.text)).replace('$allowEnter','false');
const msg=(r,t)=>`<div data-role="${r}" class="message">${t}</div>`;
const dom=new JSDOM(`<h1>group</h1><main id=l>${msg('user','hi')}${msg('assistant','hi jaan')}</main><textarea></textarea><button aria-label="Send message">x</button>`,{url:'https://muse.ai/thread/abc',runScripts:'outside-only'});
const w=dom.window;
w.HTMLElement.prototype.getBoundingClientRect=()=>({width:300,height:40,top:10,left:0,bottom:50});
const run=(n,v)=>w.eval(make(n,v));
let ok=[];const t=(n,c)=>{ok.push(c);console.log((c?'PASS ':'FAIL ')+n);};
for(const n of ['probeJs','scrollChatListJs','clickGroupJs','openSidebarJs','composerJs','titleJs','diagJs']){try{run(n);t(n+' runs',true)}catch(e){t(n+' '+e.message,false)}}
const probe=JSON.parse(run('probeJs'));t('probe sees group + composer',probe.title==='group'&&probe.composer&&!probe.login);
t('fill',run('fillJs',{text:'hi'})==='filled');
t('submit',run('submitJs')==='clicked');
w.document.querySelector('textarea').value='';
t('composer cleared',run('stillTypedJs',{text:'hi'})==='no');
const l=w.document.getElementById('l');
l.insertAdjacentHTML('beforeend',msg('user','hi'));
t('no history leak while waiting',JSON.parse(run('replyJs',{text:'hi'})).text==='');
l.insertAdjacentHTML('beforeend',msg('assistant','hi jaan'));
let r=JSON.parse(run('replyJs',{text:'hi'}));t('identical short reply captured',r.text==='hi jaan'&&!r.stop);
l.insertAdjacentHTML('afterend','<button>Stop</button>');
t('stop button detected',JSON.parse(run('replyJs',{text:'hi'})).stop===true);
// The page echoes our own prompt with a "You:" label before the agent answers.
const sent='[Mikasa] hello (reply max 30 words, or IGNORE)';
run('submitJs');
l.insertAdjacentHTML('beforeend','<div class="message">You:'+sent+'</div>');
t('own echo is not a reply',JSON.parse(run('replyJs',{text:sent})).text!==sent&&!/Mikasa\]/.test(JSON.parse(run('replyJs',{text:sent})).text));
l.insertAdjacentHTML('beforeend',msg('assistant','IGNORE'));
t('reply after echo captured',JSON.parse(run('replyJs',{text:sent})).text==='IGNORE');
console.log(ok.filter(Boolean).length+'/'+ok.length);
