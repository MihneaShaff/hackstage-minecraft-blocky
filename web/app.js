'use strict';

const $ = id => document.getElementById(id);
const token = new URLSearchParams(location.hash.slice(1)).get('t');
if (token !== null) history.replaceState(null, '', location.pathname + location.search);
const api = new URLSearchParams(location.search).has('demo') ? demoApi() : request;
const reduced = matchMedia('(prefers-reduced-motion: reduce)');
const modal = document.querySelector('dialog');
let wheel, player, busy = false, rotation = 0, tab, version = 0;
let muted = false, audio, toastTimeout;

async function request(path, body) {
  const options = {credentials: 'same-origin'};
  if (body) Object.assign(options, {
    method: 'POST', headers: {'Content-Type':'application/json'}, body: JSON.stringify(body)
  });
  const reply = await fetch('/api/' + path, options);
  if (!reply.ok) {
    const details = await reply.json().catch(() => ({}));
    throw {...details, status: reply.status};
  }
  return reply.status === 204 ? null : reply.json();
}

function demoApi() {
  const segments = [
    ['promenada4','4 BILETE PROMENADA','4 bilete gratis pe Promenada NEBUNIRU','ticket4','#f5b014',1,'Vino cu inca trei prieteni pe Promenada.'],
    ['bilet','BILET GRATIS','Bilet gratis la NEBUNIRU','ticket','#ff5fb0',2,'Ai o zi in statiune, din partea casei.'],
    ['d30','-30% BILET','30% reducere la biletul NEBUNIRU','percent','#8a3ffc',6,'Platesti doar 70% din pretul biletului.'],
    ['d20','-20% CONCERTE','20% reducere la biletele de concert','percent','#43e0ff',10,'Alege concertul preferat si plateste mai putin.'],
    ['party','INTRARE PARTY','Intrare gratuita la un after party NEBUNIRU','party','#e03ac8',4,'Continua distractia dupa concert.'],
    ['vip','ZI VIP','O zi cu acces in zona VIP','vip','#ff8a3d',2,'Descopera zona VIP pentru o zi.'],
    ['d10','-10% BILET','10% reducere la biletul NEBUNIRU','percent','#7ee04a',20,'Economisesti 10% la cumpararea unui bilet.'],
    ['tricou','TRICOU','Tricou NEBUNIRU','shirt','#f5f1ea',5,'Ia acasa tricoul statiunii. Bronzul nu e inclus.'],
    ['puncte','+25 PUNCTE','25 de puncte inapoi in joc','coin','#f5b014',25,'Punctele au intrat deja in contul tau.'],
    ['retry','MAI INCEARCA','Mai incearca','retry','#3a2a5c',25,'Poate ai mai mult noroc data viitoare!']
  ].map(([id,short,title,icon,color,chance,description]) =>
    ({id,short,title,icon,color,chance,description}));
  const settings = {cost:50,dailySpins:5,unit:'puncte'};
  const user = {...settings,name:'DemoPlayer',balance:260,spinsToday:0};
  const wins = [];
  let active = true;
  return async path => {
    if (path === 'wheel') return {...settings,segments};
    if (path === 'login') active = true;
    if (!active) throw {status:401};
    if (path === 'me' || path === 'login') return {...user};
    if (path === 'logout') { active = false; return; }
    if (path === 'wins') return {wins:[...wins]};
    if (path !== 'spin') throw {status:404};
    if (user.spinsToday >= settings.dailySpins) throw {status:429};
    if (user.balance < settings.cost) throw {status:409,balance:user.balance};
    let draw = Math.random() * 100;
    const segment = segments.findIndex(s => (draw -= s.chance) < 0);
    const {id,title,description} = segments[segment];
    const block = () => Math.floor(Math.random()*36**4).toString(36).padStart(4,'0').toUpperCase();
    const code = ['retry','puncte'].includes(id) ? null : 'NBR-' + block() + '-' + block();
    user.balance += (id === 'puncte' ? 25 : 0) - settings.cost;
    user.spinsToday++;
    wins.unshift({id,title,code,at:new Date().toISOString()});
    return {segment,prize:{id,title,description,code},balance:user.balance,spinsToday:user.spinsToday};
  };
}

const paths = {
  ticket:'M2 5h20v5a2 2 0 0 0 0 4v5H2v-5a2 2 0 0 0 0-4ZM15 6v2m0 3v2m0 3v2',
  ticket4:'M5 6V3h14v3M2 8h20v4a2 2 0 0 0 0 4v4H2v-4a2 2 0 0 0 0-4ZM13 17v-6l-4 4h6',
  percent:'M5 19 19 5M9 6.5a2.5 2.5 0 1 1-5 0 2.5 2.5 0 0 1 5 0M20 17.5a2.5 2.5 0 1 1-5 0 2.5 2.5 0 0 1 5 0',
  vip:'M4 17 2 6l6 5 4-8 4 8 6-5-2 11ZM5 21h14',
  party:'M2 22 7 8l9 9ZM10 7q4 0 1-5M14 10l5-5m-2 8q3-3 5 0M5 4h.1M16 2h.1M21 18h.1',
  shirt:'M8 3q4 6 8 0l6 4-3 5-2-1v10H7V11l-2 1-3-5Z',
  coin:'M8 2h8v2h4v4h2v8h-2v4h-4v2H8v-2H4v-4H2V8h2V4h4ZM11 8v8h2V8Z',
  retry:'M4 10a8 8 0 1 1 1 7M4 4v6h6',
  star:'m12 2 3 6 7 1-5 5 1 7-6-3-6 3 1-7-5-5 7-1Z',
  sound:'M3 9h4l5-4v14l-5-4H3ZM16 9q3 3 0 6M19 5q6 7 0 14',
  mute:'M3 9h4l5-4v14l-5-4H3ZM16 10l5 5m0-5-5 5',
  turns:'M3 10a9 9 0 0 1 16-4l2 3m0-6v6h-6M21 14a9 9 0 0 1-16 4l-2-3m0 6v-6h6'
};
function icon(key,x=0,y=0,size='1.4em') {
  const path = Object.hasOwn(paths,key) ? paths[key] : paths.star;
  return `<svg aria-hidden="true" x="${x}" y="${y}" width="${size}" height="${size}" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="${path}"/></svg>`;
}
const escapeText = text => String(text ?? '').replaceAll('&','&amp;').replaceAll('<','&lt;').replaceAll('>','&gt;');
const color = s => /^#[0-9a-f]{6}$/i.test(s?.color) ? s.color : '#ff5fb0';
function ink(hex) {
  const rgb = hex.slice(1).match(/../g).map(c => {
    const v = parseInt(c,16)/255;
    return v <= .04045 ? v/12.92 : ((v+.055)/1.055)**2.4;
  });
  return .2126*rgb[0]+.7152*rgb[1]+.0722*rgb[2] > .179 ? '#10091a' : 'white';
}
function drawWheel() {
  const n = wheel.segments.length;
  const x = 300*Math.sin(Math.PI/n), y = -300*Math.cos(Math.PI/n);
  $('rotor').innerHTML = `<defs><radialGradient id="depth">
    <stop stop-opacity=".45"/><stop offset=".54" stop-opacity="0"/>
    <stop offset=".89" stop-color="white" stop-opacity=".12"/>
    <stop offset="1" stop-opacity=".18"/></radialGradient></defs>` +
    wheel.segments.map((s,i) => {
      const lines = s.short.split(' ');
      if (lines.length > 2) lines.splice(0,2,lines.slice(0,2).join(' '));
      const size = 23;
      return `<g transform="rotate(${i*360/n})" color="${ink(color(s))}">
        <path d="M0 0L${-x} ${y}A300 300 0 0 1 ${x} ${y}Z" fill="${color(s)}" stroke="#220c39" stroke-width="3"/>
        ${icon(s.icon,-20,-270,40)}
        <text fill="currentColor" font-family="Arial,sans-serif" font-weight="1000" font-size="${size}" stroke="currentColor" stroke-width=".55" text-anchor="middle">
        ${lines.map((l,j)=>`<tspan x="0" y="${-204+j*25+(lines.length===1?10:0)}">${escapeText(l)}</tspan>`).join('')}</text></g>`;
    }).join('') + '<circle r="300" fill="url(#depth)"/>';
  // Keep the text inside each wedge even with wide system fonts.
  for (const line of $('rotor').querySelectorAll('tspan')) {
    const width = -2 * Number(line.getAttribute('y')) * Math.tan(Math.PI/n) - 13;
    if (line.getComputedTextLength() > width) {
      line.setAttribute('lengthAdjust','spacingAndGlyphs');
      line.setAttribute('textLength',width);
    }
  }
  $('lights').innerHTML = Array.from({length:40},(_,i)=>{
    const a = i*Math.PI/20;
    return `<i style="--n:${i%10};left:${50+47.5*Math.sin(a)}%;top:${50-47.5*Math.cos(a)}%"></i>`;
  }).join('');
}

function toast(message) {
  clearTimeout(toastTimeout);
  $('toast').hidden = false;
  $('toast').textContent = message;
  toastTimeout = setTimeout(()=> $('toast').hidden = true, 4200);
}
function voucher(code) {
  return code ? `<div class="voucher"><code>${escapeText(code)}</code><button class="copy">Copiaza</button></div>` : '';
}
document.addEventListener('click',async e => {
  const button = e.target.closest('.copy');
  if (!button) return;
  const code = button.previousElementSibling;
  try {
    await navigator.clipboard.writeText(code.textContent);
    button.textContent = 'Copiat!';
  } catch {
    // Private HTTP networks may lack the async clipboard API.
    const selection = getSelection();
    selection.selectAllChildren(code);
    let ok = false;
    try { ok = document.execCommand('copy'); } catch {}
    button.textContent = ok ? 'Copiat!' : 'Copiaza manual';
  }
});
function symbol(s) {
  const tone = ink(color(s)) === 'white' ? '#c298ff' : color(s);
  return `<span class="symbol" style="--tone:${tone}">${icon(s?.icon)}</span>`;
}
const segmentFor = prize => wheel.segments.find(s => s.id === prize.id);
async function showTab(next) {
  tab = next;
  const current = ++version;
  const list = $('list');
  list.scrollTop = 0;
  document.querySelectorAll('nav button').forEach(b=>b.setAttribute('aria-pressed', b.id===next));
  if (tab === 'prizes') {
    list.innerHTML = wheel.segments.map(s => `<div class="row">${symbol(s)}
      <div><b>${escapeText(s.title)}</b><p>${escapeText(s.description)}</p></div>
      <b class="odds">${Number(s.chance)}%</b></div>`).join('');
  } else if (tab === 'earn') {
    list.innerHTML = ['Activari de brand','Brand Quest','Sport','Trambuline','Sah','Labirint','Beraria']
      .map(t=>`<div class="row">${symbol({icon:'coin',color:'#f5b014'})}<b>${t}</b></div>`).join('');
  } else {
    list.innerHTML = '<div class="row">Se incarca...</div>';
    try {
      const {wins} = await api('wins');
      if (current !== version) return;
      list.innerHTML = wins.sort((a,b)=>Date.parse(b.at)-Date.parse(a.at)).map(w =>
        `<div class="row">${symbol(segmentFor(w))}<div><b>${escapeText(w.title)}</b>
        <p>${new Date(w.at).toLocaleString('ro-RO')}</p>${voucher(w.code)}</div></div>`
      ).join('') || '<div class="row">Inca nu ai premii. Invarte roata!</div>';
    } catch (e) {
      if (e.status === 401) expire();
      else if (current === version) {
        list.innerHTML = '<div class="row">Apasa din nou pe Premiile mele.</div>';
        toast('Nu am putut incarca premiile.');
      }
    }
  }
}

function update() {
  $('account').hidden = $('stats').hidden = $('history').hidden = $('earn').hidden = !player;
  $('suffix').hidden = $('steps').hidden = !!player;
  let reason = '';
  if (player) {
    $('name').textContent = player.name;
    $('avatar').textContent = player.name[0].toUpperCase();
    $('amount').textContent = player.balance;
    $('price').innerHTML = icon('coin') + 'Cost: <b>'+Number(player.cost)+' puncte</b> / invartire';
    $('today').innerHTML = icon('turns') + 'Invartiri azi: <b>'+Number(player.spinsToday)+' din '+Number(player.dailySpins)+'</b>';
    if (player.spinsToday >= player.dailySpins) reason = 'Ai atins limita de azi. Revino maine!';
    else if (player.balance < player.cost) reason = 'Mai ai nevoie de '+(player.cost-player.balance)+' puncte.';
  }
  $('reason').textContent = reason;
  $('spin').disabled = !player || !!reason || busy;
  $('logout').disabled = busy;
  $('rotor').classList.toggle('idle',!player);
}
function signOut(note) {
  player = null;
  busy = false;
  modal.close();
  $('result').replaceChildren();
  $('name').textContent = $('amount').textContent = $('avatar').textContent = '';
  $('note').textContent = note;
  update();
  if (wheel) showTab('prizes');
}
function expire() {
  signOut('Sesiunea a expirat. Scrie /ne site in joc pentru un link nou.');
}
$('logout').onclick = async () => {
  busy = true;
  update();
  try { await api('logout',{}); signOut(''); }
  catch(e) {
    if (e.status === 401) return expire();
    busy = false;
    update();
    toast('Nu te-am putut deconecta. Incearca din nou.');
  }
};
document.querySelectorAll('nav button').forEach(b=>b.onclick=()=>showTab(b.id));

function enableAudio() {
  if (muted || !window.AudioContext) return;
  try {
    audio ??= new AudioContext();
    if (audio.state === 'suspended') audio.resume().catch(()=>{});
  } catch {}
}
function tick() {
  if (muted || !audio || audio.state !== 'running') return;
  const t = audio.currentTime, osc = audio.createOscillator(), gain = audio.createGain();
  osc.frequency.setValueAtTime(1150,t);
  osc.frequency.exponentialRampToValueAtTime(340,t+.035);
  gain.gain.setValueAtTime(.09,t);
  gain.gain.exponentialRampToValueAtTime(.0001,t+.04);
  osc.connect(gain).connect(audio.destination);
  osc.start(t);
  osc.stop(t+.045);
}
function soundButton() {
  $('sound').innerHTML = icon(muted?'mute':'sound');
  $('sound').setAttribute('aria-pressed',!muted);
}
$('sound').onclick = () => { muted = !muted; soundButton(); enableAudio(); };

function animate(segment, balance) {
  // Segment i starts i steps clockwise from the pointer. Cancel that
  // offset, always moving forward from the previous winning position.
  const step = 360/wheel.segments.length;
  const target = (360-segment*step)%360;
  const distance = (target-rotation+360)%360 + (reduced.matches?0:6*360);
  const start = performance.now(), from = player.balance;
  let boundary = Math.round(rotation/step);
  return new Promise(resolve => {
    function frame(now) {
      const t = Math.min(1,Math.max(0,now-start)/(reduced.matches?220:5900));
      const angle = rotation + distance*(1-(1-t)**3.6);
      $('rotor').style.transform = 'rotate('+(t===1?target:angle)+'deg)';
      const next = Math.floor(angle/step+.5);
      if (next !== boundary && !reduced.matches) tick();
      boundary = next;
      $('amount').textContent = Math.round(from+(balance-from)*Math.min(t*5,1));
      if (t<1) requestAnimationFrame(frame);
      else { rotation = target; resolve(); }
    }
    requestAnimationFrame(frame);
  });
}

$('spin').onclick = async () => {
  if (busy || !player || $('spin').disabled) return;
  enableAudio();
  busy = true;
  update();
  const session = player;
  const disc = document.querySelector('.disc');
  disc.classList.add('spinning');
  try {
    const data = await api('spin',{});
    if (session !== player) return;
    if (!wheel.segments[data.segment]) throw Error();
    await animate(data.segment,data.balance);
    if (session !== player) return;
    player.balance = data.balance;
    player.spinsToday = data.spinsToday;
    result(data.prize);
    if (tab === 'history') showTab(tab);
  } catch (e) {
    if (e.status === 401) expire();
    else if (session === player) {
      if (e.status === 409) player.balance = e.balance;
      if (e.status === 429) player.spinsToday = player.dailySpins;
      toast(({409:'Nu ai destule puncte.',429:'Ai atins limita de azi.',503:'Serverul e ocupat. Incearca din nou.'})[e.status] ||
        'Nu am primit rezultatul. Verifica Premiile mele.');
    }
  } finally {
    busy = false;
    disc.classList.remove('spinning');
    update();
  }
};
function result(prize) {
  $('result').innerHTML = symbol(segmentFor(prize)) +
    `<h2 id="title">${prize.code?'Ai castigat!':escapeText(prize.title)}</h2>
    ${prize.code?'<b>'+escapeText(prize.title)+'</b>':''}
    <p>${escapeText(prize.description)}</p>${voucher(prize.code)}
    ${prize.code?'<p>Arata-l la casa de bilete NEBUNIRU</p>':''}`;
  modal.showModal();
  if (prize.code && !reduced.matches) confetti();
}
$('close').onclick = $('done').onclick = () => modal.close();
function confetti() {
  const canvas = modal.querySelector('canvas'), ctx = canvas.getContext('2d');
  const w = canvas.width = innerWidth, h = canvas.height = innerHeight;
  // Launch from both sides with gravity in pixels per second squared.
  const pieces = Array.from({length:150},(_,i)=>({
    side:i%2, vx:(.1+Math.random()*.7)*w, vy:(.6+Math.random()*.8)*h,
    fill:color(wheel.segments[i%wheel.segments.length])
  }));
  const start = performance.now();
  function frame(now) {
    const t = (now-start)/1000;
    ctx.clearRect(0,0,w,h);
    if (!modal.open || t>2.5 || reduced.matches) return;
    for (const p of pieces) {
      ctx.save();
      ctx.translate(p.side?w-p.vx*t:p.vx*t,.63*h-p.vy*t+.82*h*t*t);
      ctx.rotate(p.vx+8*t);
      ctx.fillStyle = p.fill;
      ctx.fillRect(-5,-4,10,8*Math.cos(t*10+p.vy));
      ctx.restore();
    }
    requestAnimationFrame(frame);
  }
  requestAnimationFrame(frame);
}
async function init() {
  soundButton();
  $('coin').innerHTML = icon('coin');
  let configStatus;
  const config = api('wheel').catch(e => { configStatus = e.status; return null; });
  let note = '';
  try {
    if (token !== null) {
      $('note').textContent = 'Te conectam...';
      await api('login',{token});
    }
    player = await api('me');
  } catch(e) {
    if (e.status === 404 && token !== null)
      note = 'Linkul a expirat sau a fost deja folosit. Scrie din nou /ne site in joc.';
    else if (e.status === 401)
      note = ''; // no session yet: a first visit is a guest, not an expired session
    else note = 'Conectarea a esuat. Reincarca pagina.';
  }
  wheel = await config;
  if (!wheel) {
    if (configStatus === 401) expire();
    else $('note').textContent = note;
    const retry = document.createElement('button');
    retry.textContent = 'Roata nu s-a incarcat. Incearca din nou.';
    retry.onclick = () => location.reload();
    $('note').append(document.createElement('br'),retry);
    return;
  }
  drawWheel();
  $('note').textContent = note;
  update();
  showTab('prizes');
}
init();
