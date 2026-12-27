// Simulateur local de l'API Bot de Telegram, pour tester sans jeton ni téléphone.
// Lancement : node tools/telegram-simulator/server.mjs   puis http://localhost:9097
import http from 'node:http';

const PORT = 9097;
const updates = [];
const messages = [];
let updateId = 1;
let messageId = 1;
let waiting = null;

const push = (update) => {
  updates.push({ update_id: updateId++, ...update });
  waiting?.();
};

const page = `<!doctype html><html lang="fr"><meta charset="utf-8"><title>Simulateur Telegram</title>
<style>body{margin:0;font:15px system-ui;background:#dfe7ee;display:flex;justify-content:center}
main{width:440px;height:100vh;display:flex;flex-direction:column;background:#eaf0f5}
header{background:#3f6f94;color:#fff;padding:12px 16px}header small{display:block;opacity:.85}
#log{flex:1;overflow:auto;padding:14px;display:flex;flex-direction:column;gap:8px}
.m{max-width:80%;padding:9px 12px;border-radius:12px;background:#fff;white-space:pre-wrap;align-self:flex-start}
.m.me{background:#d8f3c8;align-self:flex-end}.b{display:flex;gap:6px;margin-top:8px}
.b button{flex:1;padding:7px;border:1px solid #9db7cc;border-radius:8px;background:#f3f8fc;cursor:pointer}
form{display:flex;gap:8px;padding:10px;background:#fff}input{flex:1;padding:9px;border:1px solid #ccd7e0;border-radius:8px}</style>
<main><header>Chatbot E-Bank<small>Simulateur local de l'API Telegram, utilisateur <span id="u"></span></small></header>
<div id="log"></div><form><input autocomplete="off" placeholder="Message"><button>Envoyer</button></form></main>
<script>
const user=Number(new URLSearchParams(location.search).get('user')||1001);u.textContent=user;let count=-1;
const post=(path,body)=>fetch(path,{method:'POST',body:JSON.stringify({user,...body})}).then(refresh);
async function refresh(){const list=await(await fetch('/sim/messages?user='+user)).json();if(list.length===count)return;count=list.length;
log.replaceChildren(...list.map(m=>{const d=document.createElement('div');d.className='m'+(m.me?' me':'');d.textContent=m.text;
if(m.buttons){const b=document.createElement('div');b.className='b';for(const x of m.buttons){const e=document.createElement('button');e.textContent=x.text;e.onclick=()=>post('/sim/click',{data:x.callback_data});b.append(e)}d.append(b)}return d}));log.scrollTop=1e9}
document.querySelector('form').onsubmit=e=>{e.preventDefault();const i=document.querySelector('input');if(i.value.trim())post('/sim/message',{text:i.value});i.value=''};
setInterval(refresh,500);refresh();</script></html>`;

http.createServer(async (req, res) => {
  const url = new URL(req.url, 'http://localhost');
  let raw = '';
  for await (const chunk of req) raw += chunk;
  const body = raw ? JSON.parse(raw) : {};
  const json = (value) => {
    res.writeHead(200, { 'Content-Type': 'application/json' });
    res.end(JSON.stringify(value));
  };

  if (url.pathname === '/') {
    res.writeHead(200, { 'Content-Type': 'text/html' });
    return res.end(page);
  }
  // côté utilisateur
  if (url.pathname === '/sim/messages') {
    return json(messages.filter((m) => m.user === Number(url.searchParams.get('user'))));
  }
  if (url.pathname === '/sim/message') {
    messages.push({ user: body.user, me: true, text: body.text });
    push({ message: { message_id: messageId++, from: { id: body.user }, chat: { id: body.user, type: 'private' }, text: body.text } });
    return json({ ok: true });
  }
  if (url.pathname === '/sim/click') {
    push({ callback_query: { id: String(messageId++), from: { id: body.user }, data: body.data } });
    return json({ ok: true });
  }
  // côté bot
  const method = url.pathname.split('/').pop();
  if (method === 'getUpdates') {
    while (updates.length && updates[0].update_id < body.offset) updates.shift();
    if (!updates.length) {
      await new Promise((resolve) => { waiting = resolve; setTimeout(resolve, (body.timeout ?? 0) * 1000); });
      waiting = null;
    }
    return json({ ok: true, result: updates });
  }
  if (method === 'sendMessage') {
    messages.push({ user: body.chat_id, text: body.text, buttons: body.reply_markup?.inline_keyboard?.[0] });
  }
  return json({ ok: true, result: true });
}).listen(PORT, '127.0.0.1', () => console.log(`Simulateur Telegram : http://localhost:${PORT}`));
