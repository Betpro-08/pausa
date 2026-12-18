// Pausa web: estado, pantallas y lógica (aperturas, Loomy, tienda, sobres y misiones).
'use strict';
{
// ================= Estado =================
const KEY = 'pausa.v1';
const pad2 = n => String(n).padStart(2, '0');
const dayKey = (d = new Date()) => `${d.getFullYear()}-${pad2(d.getMonth() + 1)}-${pad2(d.getDate())}`;
const addDays = (key, n) => { const [y, m, d] = key.split('-').map(Number); return dayKey(new Date(y, m - 1, d + n)); };
const esc = s => String(s).replace(/[&<>"']/g, ch => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' })[ch]);

function fresh() {
  return { v: 1, name: 'Loomy', coins: 150, owned: [], packs: ['plata'], eq: { body: 'menta', eyes: 'noche', acc: 'brote', outfit: 'ninguna', bg: 'bg_noche' },
    apps: [], days: {}, claims: {}, ach: {}, created: dayKey(), opened: 0, welcomed: false };
}
let S;
try { S = Object.assign(fresh(), JSON.parse(localStorage.getItem(KEY) || 'null') || {}); } catch (e) { S = fresh(); }
let storageOk = true;
function save() { try { localStorage.setItem(KEY, JSON.stringify(S)); } catch (e) { storageOk = false; } }
save();

const day = (k = dayKey()) => S.days[k] || { opens: [], backs: [] };
function dayW(k = dayKey()) { if (!S.days[k]) S.days[k] = { opens: [], backs: [] }; return S.days[k]; }
const appByName = n => S.apps.find(a => a.name.toLowerCase() === String(n).toLowerCase());
const opensOf = (k, name) => day(k).opens.filter(o => !name || o.a.toLowerCase() === name.toLowerCase()).length;
const limitTotal = () => S.apps.reduce((a, b) => a + b.limit, 0);
const remaining = (app, k = dayKey()) => Math.max(0, app.limit - opensOf(k, app.name));

/** Un día está cumplido si a ninguna app se le acabaron las aperturas. */
function dayMet(k) { return S.apps.every(a => opensOf(k, a.name) < a.limit); }
function streak() {
  let n = 0, k = addDays(dayKey(), -1);
  while (k >= S.created && dayMet(k)) { n++; k = addDays(k, -1); if (n > 999) break; }
  return n;
}
function bestStreak() { S.best = Math.max(S.best || 0, streak()); return S.best; }
function petState() {
  const lt = limitTotal();
  const ratio = lt ? opensOf(dayKey()) / lt : 0;
  const base = 100 * (1 - ratio / 1.05);
  const bonus = ratio < 1 ? Math.min(streak(), 7) * 3 : 0;
  const health = Math.max(0, Math.min(100, Math.round(base + bonus)));
  const mood = health >= 75 ? RADIANT : health >= 55 ? HAPPY : health >= 35 ? CALM : health >= 15 ? SAD : SICK;
  return { health, mood, ratio };
}

// ================= Tienda =================
const owns = id => { const it = itemById(id); return !!it && (it.price === 0 || S.owned.includes(id)); };
function look(over) {
  const pick = (kind, def) => { const it = itemById(S.eq[kind]); return it && it.kind === kind && owns(it.id) ? it : itemById(def); };
  const l = { body: pick('body', 'menta').skin, eyes: pick('eyes', 'noche').skin, acc: pick('acc', 'ninguno').id, outfit: pick('outfit', 'ninguna').id };
  return over ? lookWith(l, over) : l;
}
function equip(it) { if (owns(it.id)) { S.eq[it.kind] = it.id; save(); } }
function buy(it) {
  if (owns(it.id)) { equip(it); return true; }
  if (S.coins < it.price) return false;
  S.coins -= it.price; S.owned.push(it.id); equip(it); save(); return true;
}
const currentBg = () => (owns(S.eq.bg) ? itemById(S.eq.bg) : itemById('bg_noche')).bg;

function openPack(tierId) {
  const i = S.packs.indexOf(tierId);
  if (i < 0) return null;
  S.packs.splice(i, 1);
  const tier = tierOf(tierId);
  let roll = Math.floor(Math.random() * 100), idx = 0;
  while (idx < 3 && roll >= tier.odds[idx]) { roll -= tier.odds[idx]; idx++; }
  const pool = r => ITEMS.filter(it => it.rarity === r && it.price > 0 && !owns(it.id));
  const order = [];
  for (let j = idx; j < DROP_RARITIES.length; j++) order.push(DROP_RARITIES[j]);
  for (let j = idx - 1; j >= 0; j--) order.push(DROP_RARITIES[j]);
  S.opened = (S.opened || 0) + 1;
  for (const r of order) {
    const p = pool(r);
    if (p.length) { const it = p[Math.floor(Math.random() * p.length)]; S.owned.push(it.id); save(); return { tier, item: it, rarity: r, coins: 0 }; }
  }
  S.coins += tier.fallback; save();
  return { tier, item: null, rarity: DROP_RARITIES[idx], coins: tier.fallback };
}

// ================= Misiones =================
const COIN_POOL = [
  { id: 'd_back', title: 'Renuncia a una apertura: pulsa «Mejor no» en la pantalla de aperturas', coins: 30 },
  { id: 'd_back3', title: 'Renuncia a 3 aperturas hoy', coins: 50 },
  { id: 'd_happy', title: 'Ten a Loomy feliz o radiante', coins: 20 },
  { id: 'd_half18', title: 'Llega a las 18:00 habiendo gastado menos de la mitad de tus aperturas', coins: 50 },
  { id: 'd_morning', title: 'No abras ninguna app limitada antes de las 10:00', coins: 40 },
  { id: 'd_yesterday', title: 'Haber cumplido ayer: que no se te acabaran las aperturas de ninguna app', coins: 40 },
];
const IMP_HINT = 'Mejora: <10 % bronce · 10–25 % plata · 25–40 % oro · >40 % diamante';
const CHEST_POOL = [
  { id: 'c_yesterday', title: 'Que ayer abrieras tus apps menos veces que tu media de la semana', chest: true, hint: IMP_HINT },
  { id: 'c_today20', title: 'Llega a las 20:00 con menos aperturas que tu media a esa hora', chest: true, hint: IMP_HINT },
  { id: 'c_back', title: 'Renuncia a aperturas hoy: cuantas más, mejor sobre', chest: true, hint: '1 renuncia: bronce · 2: plata · 3: oro · 5: diamante' },
  { id: 'c_first', title: 'Retrasa tu primera apertura del día', chest: true, hint: 'Desde las 10:00 bronce · 12:00 plata · 15:00 oro · 18:00 diamante' },
];
function shuffleSeeded(arr, rnd) { const a = arr.slice(); for (let i = a.length - 1; i > 0; i--) { const j = Math.floor(rnd() * (i + 1)); [a[i], a[j]] = [a[j], a[i]]; } return a; }
function dailyMissions(k = dayKey()) {
  const rnd = seeded(hashStr('pausa' + k));
  return [...shuffleSeeded(COIN_POOL, rnd).slice(0, 2), shuffleSeeded(CHEST_POOL, rnd)[0]];
}
const tierForImp = imp => imp <= 0 ? null : imp < 0.10 ? 'bronce' : imp < 0.25 ? 'plata' : imp < 0.40 ? 'oro' : 'diamante';
function weekAvg(before, f) {
  const vals = [];
  for (let i = 1; i <= 7; i++) { const k = addDays(before, -i); if (k >= S.created) vals.push(f(k)); }
  return vals.length ? vals.reduce((a, b) => a + b, 0) / vals.length : null;
}
const opensBefore = (k, hour) => day(k).opens.filter(o => new Date(o.t).getHours() < hour).length;
function chestStatus(m) {
  const now = new Date(), today = dayKey(), hr = now.getHours() + now.getMinutes() / 60;
  if (!S.apps.length) return { imp: null, tier: null, note: 'Primero añade alguna app en la pestaña Apps.' };
  switch (m.id) {
    case 'c_yesterday': {
      const y = addDays(today, -1);
      const avg = weekAvg(y, k => opensOf(k));
      if (y < S.created || avg === null) return { imp: null, tier: null, note: 'Aún no hay datos: vuelve mañana.' };
      if (avg <= 0) return { imp: null, tier: null, note: 'Tu media es 0: ¡no se puede mejorar!' };
      const imp = 1 - opensOf(y) / avg;
      return { imp, tier: tierForImp(imp) };
    }
    case 'c_today20': {
      const avg = weekAvg(today, k => opensBefore(k, 20));
      if (avg === null) return { imp: null, tier: null, note: 'Aún no hay datos: vuelve mañana.' };
      if (avg <= 0) return { imp: null, tier: null, note: 'Tu media es 0: ¡no se puede mejorar!' };
      const imp = 1 - opensBefore(today, 20) / avg;
      return { imp, tier: now.getHours() >= 20 ? tierForImp(imp) : null, wait: now.getHours() < 20 };
    }
    case 'c_back': {
      const b = day().backs.length;
      const tier = b >= 5 ? 'diamante' : b >= 3 ? 'oro' : b >= 2 ? 'plata' : b >= 1 ? 'bronce' : null;
      return { imp: b / 5, tier, count: b };
    }
    case 'c_first': {
      const first = day().opens[0];
      const h = first ? new Date(first.t).getHours() + new Date(first.t).getMinutes() / 60 : hr;
      const tier = h >= 18 ? 'diamante' : h >= 15 ? 'oro' : h >= 12 ? 'plata' : h >= 10 ? 'bronce' : null;
      return { imp: Math.min(1, h / 18), tier, first: !!first };
    }
  }
  return { imp: null, tier: null };
}
function missionDone(m) {
  if (m.chest) return !!chestStatus(m).tier;
  const now = new Date(), k = dayKey();
  switch (m.id) {
    case 'd_back': return day().backs.length >= 1;
    case 'd_back3': return day().backs.length >= 3;
    case 'd_happy': return S.apps.length > 0 && petState().mood >= HAPPY;
    case 'd_half18': return S.apps.length > 0 && now.getHours() >= 18 && opensOf(k) < limitTotal() / 2;
    case 'd_morning': return S.apps.length > 0 && now.getHours() >= 10 && opensBefore(k, 10) === 0;
    case 'd_yesterday': { const y = addDays(k, -1); return S.apps.length > 0 && y >= S.created && dayMet(y); }
  }
  return false;
}
const claimed = m => !!S.claims[dayKey() + ':' + m.id];
function claim(m) {
  if (claimed(m) || !missionDone(m)) return null;
  S.claims[dayKey() + ':' + m.id] = 1;
  if (m.chest) { const t = chestStatus(m).tier; S.packs.push(t); save(); return { pack: t }; }
  S.coins += m.coins; save(); return { coins: m.coins };
}

// ================= Logros =================
const ACH = [
  { id: 'first_gate', title: 'Primer paso', desc: 'Pasa por la pantalla de aperturas', coins: 60, test: () => Object.values(S.days).some(d => d.opens.length + d.backs.length > 0) },
  { id: 'first_back', title: 'Mejor no', desc: 'Renuncia a una apertura', coins: 60, test: () => totalBacks() >= 1 },
  { id: 'backs_10', title: 'Voluntad de hierro', desc: 'Renuncia 10 veces en total', coins: 150, test: () => totalBacks() >= 10, prog: () => totalBacks() / 10 },
  { id: 'streak_3', title: 'Tres en raya', desc: '3 días seguidos cumpliendo', coins: 100, test: () => bestStreak() >= 3, prog: () => bestStreak() / 3 },
  { id: 'streak_7', title: 'Una semana', desc: '7 días seguidos cumpliendo', coins: 150, test: () => bestStreak() >= 7, prog: () => bestStreak() / 7 },
  { id: 'streak_14', title: 'Quincena', desc: '14 días seguidos cumpliendo', coins: 250, test: () => bestStreak() >= 14, prog: () => bestStreak() / 14 },
  { id: 'streak_30', title: 'Un mes presente', desc: '30 días seguidos cumpliendo', coins: 400, test: () => bestStreak() >= 30, prog: () => bestStreak() / 30 },
  { id: 'first_pack', title: 'Rasga y descubre', desc: 'Abre tu primer sobre', coins: 60, test: () => (S.opened || 0) >= 1 },
  { id: 'collector', title: 'Coleccionista', desc: 'Consigue 25 cosméticos', coins: 250, test: () => S.owned.length >= 25, prog: () => S.owned.length / 25 },
];
const totalBacks = () => Object.values(S.days).reduce((a, d) => a + d.backs.length, 0);
function checkAchievements() {
  for (const a of ACH) {
    if (!S.ach[a.id] && a.test()) {
      S.ach[a.id] = dayKey(); S.coins += a.coins; save();
      toast('🏆', `Logro: ${a.title}`, `+${a.coins} semillas 🌱`);
    }
  }
}

// ================= Animación =================
const DPR = () => Math.min(3, window.devicePixelRatio || 1);
let painters = [];
function setupCanvas(cv, w, h) {
  const d = DPR();
  cv.width = Math.round(w * d); cv.height = Math.round(h * d);
  cv.style.width = w + 'px'; cv.style.height = h + 'px';
  const c = cv.getContext('2d'); c.setTransform(d, 0, 0, d, 0, 0);
  return c;
}
/** Registra un canvas: draw(c, t) se llama en cada fotograma si animate, si no una sola vez. */
function paint(cv, w, h, draw, animate) {
  const c = setupCanvas(cv, w, h);
  const p = { cv, c, w, h, draw };
  const run = t => { c.setTransform(DPR(), 0, 0, DPR(), 0, 0); c.clearRect(0, 0, w, h); draw(c, t); };
  p.run = run;
  run(performance.now() / 1000);
  if (animate) painters.push(p);
  return p;
}
let blink = false;
(function blinker() { setTimeout(() => { blink = true; setTimeout(() => { blink = false; blinker(); }, 140); }, 2500 + Math.random() * 2500); })();
const bobAt = t => 0.5 - 0.5 * Math.cos(Math.PI * t / 1.8);
function loop() {
  const t = performance.now() / 1000;
  painters = painters.filter(p => p.cv.isConnected);
  for (const p of painters) p.run(t);
  drawBg(t);
  requestAnimationFrame(loop);
}

// Fondo de la app
const bgCanvas = document.getElementById('bg');
let bgPreview = null, bgCtx = null, bgSize = '', bgLast = 0;
function drawBg(t) {
  const def = bgPreview || currentBg();
  const w = innerWidth, h = innerHeight, sz = `${w}x${h}x${DPR()}`;
  if (sz !== bgSize) { bgCtx = setupCanvas(bgCanvas, w, h); bgSize = sz; bgLast = -1; }
  const moving = def.type !== 'solid' && def.type !== 'gradient';
  const key = JSON.stringify(def);
  if (!moving && bgLast === key) return;
  if (moving && t - (bgLast.t || 0) < 1 / 40) return;
  bgCtx.setTransform(DPR(), 0, 0, DPR(), 0, 0);
  drawBackground(bgCtx, w, h, def, t);
  bgLast = moving ? { t } : key;
}

// ================= UI común =================
const $app = document.getElementById('app');
const $nav = document.getElementById('nav');
let tab = 'hoy', loomySec = 0, shopKind = 'body', tryId = null;
function toast(icon, title, sub = '') {
  document.querySelectorAll('.toast').forEach(e => e.remove());
  const el = document.createElement('div');
  el.className = 'toast';
  el.innerHTML = `<div style="font-size:26px">${icon}</div><div><b>${esc(title)}</b>${sub ? `<div class="muted small">${esc(sub)}</div>` : ''}</div>`;
  document.body.appendChild(el);
  setTimeout(() => el.remove(), 3600);
}
const pills = () => `${S.packs.length ? `<button class="pill" data-go="packs">🎴 ${S.packs.length}</button>` : ''}<span class="pill">🌱 ${S.coins}</span>`;
const initial = n => esc([...n][0] || '?').toUpperCase();
function appColor(name) { const cols = [0xFF9BE7C4, 0xFF8EC9F0, 0xFFF4B6C8, 0xFFF2C46D, 0xFFC7B8F5, 0xFFF29E8E, 0xFF7FDBDA]; return css(cols[Math.abs(hashStr(name)) % cols.length]); }
const rarityName = r => `<span style="color:${css(r.color)};font-weight:700">${r.label}</span>`;

function render() {
  checkAchievements();
  if (gateApp) { $nav.classList.add('hide'); renderGate(); return; }
  $nav.classList.remove('hide');
  $nav.querySelectorAll('button').forEach(b => b.classList.toggle('on', b.dataset.tab === tab));
  if (tab !== 'loomy' || loomySec !== 1) bgPreview = null;
  ({ hoy: renderHoy, loomy: renderLoomy, apps: renderApps, ajustes: renderAjustes })[tab]();
  $app.querySelectorAll('[data-go]').forEach(b => b.onclick = () => {
    const g = b.dataset.go;
    if (g === 'packs') { tab = 'loomy'; loomySec = 2; } else tab = g;
    render(); scrollTo(0, 0);
  });
}
$nav.querySelectorAll('button').forEach(b => b.onclick = () => { tab = b.dataset.tab; render(); scrollTo(0, 0); });

function petCanvas(cv, size, mood, lk, animate = true) {
  return paint(cv, size, size, (c, t) => drawPet(c, size, size, mood, lk, animate ? bobAt(t) : 0.5, animate && blink, (t / 6) % 1), animate);
}

// ================= Hoy =================
function renderHoy() {
  const ps = petState(), mood = MOODS[ps.mood], lt = limitTotal(), used = opensOf(dayKey());
  const st = streak(), backs = day().backs.length;
  $app.innerHTML = `
  <div class="top"><h1>Hoy</h1>${pills()}</div>
  <div class="card pet-wrap">
    <canvas id="pet"></canvas>
    <h2 style="margin-top:4px">${esc(S.name)} ${mood.verb}</h2>
    <p class="muted" style="margin:4px 0 12px">${mood.phrase}</p>
    <div class="bar" style="width:100%"><i style="width:${ps.health}%;background:${ps.health < 35 ? 'var(--danger)' : ps.health < 55 ? 'var(--warn)' : 'var(--accent)'}"></i></div>
    <div class="row small muted" style="width:100%;margin-top:6px"><span class="grow" style="text-align:left">Energía de ${esc(S.name)}</span><span>${ps.health} %</span></div>
  </div>
  ${S.apps.length ? `
  <div class="card">
    <div class="row"><div class="grow"><div class="big">${used}</div><div class="muted">aperturas hoy de ${lt} permitidas</div></div>
      <div style="text-align:right"><div style="font-size:28px;font-weight:700">🔥 ${st}</div><div class="muted small">${st === 1 ? 'día' : 'días'} de racha</div></div></div>
    <div class="bar" style="margin-top:14px"><i style="width:${Math.min(100, lt ? used / lt * 100 : 0)}%"></i></div>
    <p class="muted small" style="margin:10px 0 0">Renuncias hoy: <b style="color:var(--text)">${backs}</b> · Cada «Mejor no» hace feliz a ${esc(S.name)}.</p>
  </div>
  <div class="sec">Tus apps</div>
  <div class="card">${S.apps.map(a => {
    const left = remaining(a);
    return `<div class="app-row"><div class="app-ico" style="background:${appColor(a.name)}">${initial(a.name)}</div>
      <div class="grow"><b>${esc(a.name)}</b><div class="dots" style="margin-top:6px">${Array.from({ length: Math.min(a.limit, 12) }, (_, i) => `<i class="${i < left ? '' : 'off'}"></i>`).join('')}</div></div>
      <div style="text-align:right"><b>${left}</b><div class="muted small">de ${a.limit}</div></div></div>`;
  }).join('')}</div>` : `
  <div class="card"><h2>Empieza aquí</h2>
    <p class="muted">Elige qué apps quieres limitar y cuántas veces al día puedes abrirlas. Después, conecta Pausa con la app Atajos del iPhone.</p>
    <button class="btn" data-go="apps">Configurar mis apps</button></div>`}
  ${S.packs.length ? `<div class="card row"><div class="grow"><b>Tienes ${S.packs.length} ${S.packs.length === 1 ? 'sobre' : 'sobres'} sin abrir</b><div class="muted small">Cada sobre trae una carta con un cosmético para ${esc(S.name)}.</div></div><button class="sbtn" data-go="packs">Abrir</button></div>` : ''}`;
  petCanvas($app.querySelector('#pet'), 210, ps.mood, look());
}

// ================= Loomy =================
function renderLoomy() {
  $app.innerHTML = `<div class="top"><h1>${esc(S.name)}</h1>${pills()}</div>
  <div class="seg">${['Mascota', 'Tienda', 'Misiones'].map((n, i) => `<button data-s="${i}" class="${i === loomySec ? 'on' : ''}">${n}</button>`).join('')}</div>
  <div id="sec"></div>`;
  $app.querySelectorAll('.seg button').forEach(b => b.onclick = () => { loomySec = +b.dataset.s; tryId = null; render(); });
  const sec = $app.querySelector('#sec');
  [secPet, secShop, secMissions][loomySec](sec);
}

function secPet(el) {
  const ps = petState(), lk = look();
  const worn = ['body', 'eyes', 'acc', 'outfit', 'bg'].map(k => `<div class="row" style="padding:6px 0"><span class="muted grow">${KIND_NAMES[k]}</span><b>${esc((itemById(S.eq[k]) && owns(S.eq[k]) ? itemById(S.eq[k]) : itemById({ body: 'menta', eyes: 'noche', acc: 'ninguno', outfit: 'ninguna', bg: 'bg_noche' }[k])).name)}</b></div>`).join('');
  el.innerHTML = `<div class="card pet-wrap"><canvas id="pet"></canvas>
    <h2>${MOODS[ps.mood].label}</h2><p class="muted" style="margin:4px 0 0">${MOODS[ps.mood].phrase}</p></div>
    <div class="card"><b>Nombre</b><input id="nm" type="text" maxlength="16" value="${esc(S.name)}" style="margin-top:8px" autocomplete="off"></div>
    <div class="card"><b>Lleva puesto</b>${worn}<button class="btn soft" style="margin-top:10px" id="toShop">Ir a la tienda</button></div>
    <div class="card"><b>Cómo funciona</b><p class="muted" style="margin:6px 0 0">${esc(S.name)} se pone triste cuanto más gastas tus aperturas del día y se recupera con la racha de días cumplidos. Si se te acaban las aperturas de una app, se encuentra mal.</p></div>`;
  petCanvas(el.querySelector('#pet'), 250, ps.mood, lk);
  el.querySelector('#nm').onchange = e => { S.name = e.target.value.trim().slice(0, 16) || 'Loomy'; save(); render(); };
  el.querySelector('#toShop').onclick = () => { loomySec = 1; render(); };
}

function secShop(el) {
  const kinds = [['body', 'Cuerpo'], ['eyes', 'Ojos'], ['acc', 'Accesorios'], ['outfit', 'Ropa'], ['bg', 'Fondos']];
  const list = ITEMS.filter(i => i.kind === shopKind);
  const sel = itemById(tryId) || itemById(S.eq[shopKind]) || list[0];
  const isOwned = owns(sel.id), isEq = S.eq[shopKind] === sel.id && isOwned;
  bgPreview = sel.kind === 'bg' ? sel.bg : null;
  const byR = RARITY_LIST.map(r => [r, list.filter(i => i.rarity === r)]).filter(([, l]) => l.length);
  el.innerHTML = `<div class="chips">${kinds.map(([k, n]) => `<button class="chip ${k === shopKind ? 'on' : ''}" data-k="${k}">${n}</button>`).join('')}</div>
  <div class="card row" style="gap:14px">
    <canvas id="prev"></canvas>
    <div class="grow"><div class="small">${rarityName(sel.rarity)}${sel.tag ? ` · <span class="muted">${sel.tag}</span>` : ''}</div>
      <h2 style="margin:2px 0 6px">${esc(sel.name)}</h2>
      <div class="muted small" style="margin-bottom:10px">${isOwned ? (isEq ? 'Lo llevas puesto' : 'Ya es tuyo') : `Pruébalo gratis · ${sel.price} 🌱`}</div>
      <button class="sbtn ${isEq ? 'soft' : ''}" id="act" ${isEq ? 'disabled' : ''}>${isEq ? 'Equipado' : isOwned ? 'Equipar' : `Comprar · ${sel.price} 🌱`}</button></div>
  </div>
  ${byR.map(([r, l]) => `<div class="rh"><b style="color:${css(r.color)}">${r.label}</b><span class="muted small">${r === RARITY.LEGENDARIO ? 'Solo en la tienda · nunca sale en sobres' : `${l.filter(i => owns(i.id)).length}/${l.length}`}</span></div>
    <div class="grid">${l.map(i => `<button class="tile ${i.id === sel.id ? 'sel' : ''}" data-i="${i.id}" style="border-color:${r.order ? css(withAf(r.color, 0.45)) : 'transparent'};box-shadow:${r.order ? `0 0 18px ${css(withAf(r.color, 0.14))}` : 'none'}">
      ${S.eq[shopKind] === i.id && owns(i.id) ? '<span class="ok">●</span>' : ''}<canvas data-t="${i.id}"></canvas><div class="nm">${esc(i.name)}</div><div class="pr">${owns(i.id) ? 'Tuyo' : `${i.price} 🌱`}</div></button>`).join('')}</div>`).join('')}`;
  el.querySelectorAll('.chip').forEach(b => b.onclick = () => { shopKind = b.dataset.k; tryId = null; render(); });
  el.querySelectorAll('.tile').forEach(b => b.onclick = () => { tryId = b.dataset.i; render(); });
  el.querySelector('#act').onclick = () => {
    if (owns(sel.id)) { equip(sel); toast('✨', `${sel.name} equipado`); }
    else if (buy(sel)) toast('🛍️', `¡${sel.name} es tuyo!`, `Te quedan ${S.coins} semillas`);
    else toast('🌱', 'Te faltan semillas', `Necesitas ${sel.price - S.coins} más. Consíguelas con las misiones.`);
    tryId = null; render();
  };
  const pv = el.querySelector('#prev');
  if (sel.kind === 'bg') paint(pv, 110, 110, (c, t) => { c.save(); rrPath(c, 0, 0, 110, 110, 18); c.clip(); drawBackground(c, 110, 110, sel.bg, t); c.restore(); }, true);
  else petCanvas(pv, 120, HAPPY, look(sel));
  const base = look();
  el.querySelectorAll('canvas[data-t]').forEach(cv => {
    const it = itemById(cv.dataset.t);
    if (it.kind === 'bg') paint(cv, 76, 76, (c, t) => { c.save(); rrPath(c, 0, 0, 76, 76, 14); c.clip(); drawBackground(c, 76, 76, it.bg, 3); c.restore(); }, false);
    else paint(cv, 80, 80, (c) => drawPet(c, 80, 80, HAPPY, lookWith(base, it), 0.5, false, 0.1), false);
  });
}

function secMissions(el) {
  const ms = dailyMissions();
  el.innerHTML = `<p class="muted" style="margin:0 4px 6px">Las misiones dan semillas 🌱 para la tienda o sobres 🎴 con cartas: cuanto más mejores, mejor sobre.</p>
  <div class="sec">Tus sobres</div>
  <div class="card"><div class="row" style="justify-content:space-around;gap:4px">${TIERS.map(t => {
    const n = S.packs.filter(p => p === t.id).length;
    return `<button data-open="${t.id}" ${n ? '' : 'disabled'} style="background:none;border:0;color:inherit;font:inherit;padding:4px;flex:1;display:flex;flex-direction:column;align-items:center;cursor:${n ? 'pointer' : 'default'}">
      <span style="position:relative;opacity:${n ? 1 : 0.3}"><canvas data-pack="${t.id}" data-n="${n}"></canvas>${n ? `<b style="position:absolute;top:-6px;right:-8px;background:var(--accent);color:var(--on-accent);border-radius:99px;padding:1px 7px;font-size:12px">${n}</b>` : ''}</span>
      <span style="font-size:13px;margin-top:6px;color:${n ? 'var(--text)' : 'var(--muted)'}">${t.short}</span><span style="font-size:12px;font-weight:600;color:${n ? 'var(--accent)' : 'var(--muted)'}">${n ? 'Abrir' : '—'}</span></button>`;
  }).join('')}</div>
  <div style="margin-top:12px">${TIERS.map(t => `<div class="row" style="gap:8px;margin:5px 0"><span class="small" style="width:62px">${t.short}</span>
    <div class="grow" style="display:flex;height:8px;border-radius:99px;overflow:hidden">${DROP_RARITIES.map((r, i) => t.odds[i] ? `<i style="flex:${t.odds[i]};background:${css(r.color)}"></i>` : '').join('')}</div>
    <span class="muted" style="font-size:11px;width:118px;white-space:nowrap;text-align:right">${t.odds.filter(o => o).map(o => o + ' %').join(' · ')}</span></div>`).join('')}</div>
  <div class="row small muted" style="flex-wrap:wrap;gap:10px;margin-top:6px">${DROP_RARITIES.map(r => `<span><i style="display:inline-block;width:8px;height:8px;border-radius:50%;background:${css(r.color)}"></i> ${r.label}</span>`).join('')}</div>
  <p class="small" style="color:${css(RARITY.LEGENDARIO.color)};margin:8px 0 0">Los objetos legendarios nunca salen en sobres: solo se consiguen en la tienda.</p></div>
  <div class="sec">Misiones de hoy</div>
  ${ms.map((m, i) => {
    const done = missionDone(m), cl = claimed(m);
    let sub;
    if (m.chest) {
      const cs = chestStatus(m);
      if (cl) sub = `<span style="color:var(--accent)">🎴 Sobre reclamado</span>`;
      else if (cs.tier) sub = `<span style="color:var(--accent)">🎴 Te toca: ${tierOf(cs.tier).label.toLowerCase()}</span>`;
      else if (cs.note) sub = `<span class="muted">🎴 ${esc(cs.note)}</span>`;
      else if (cs.wait && cs.imp !== null) { const tt = tierForImp(cs.imp); sub = `<span class="muted">🎴 Sobre · ahora vas ${cs.imp > 0 ? Math.round(cs.imp * 100) + ' % mejor' : 'peor que tu media'}${tt ? ` (${tierOf(tt).short.toLowerCase()})` : ''}; se decide a las 20:00</span>`; }
      else sub = `<span class="muted">🎴 Sobre de cartas</span>`;
      sub += `<div class="muted" style="font-size:12px;margin-top:3px">${m.hint}</div>`;
    } else sub = `<span class="muted">🌱 ${m.coins} semillas</span>`;
    return `<div class="card mission"><div class="grow"><div class="t">${esc(m.title.replace('Loomy', S.name))}</div><div class="small" style="margin-top:4px">${sub}</div></div>
      ${cl ? `<span class="muted small">${m.chest ? 'Sobre ✓' : 'Hecho ✓'}</span>` : done ? `<button class="sbtn" data-claim="${i}">Reclamar</button>` : '<span class="muted small">Pendiente</span>'}</div>`;
  }).join('')}
  <div class="sec">Logros</div>
  <div class="card">${ACH.map(a => {
    const got = !!S.ach[a.id], p = got ? 1 : a.prog ? Math.max(0, Math.min(1, a.prog())) : 0;
    return `<div class="app-row"><div class="app-ico" style="background:${got ? 'var(--accent)' : 'var(--surface2)'};color:${got ? 'var(--on-accent)' : 'var(--muted)'}">${got ? '✓' : '🏆'}</div>
      <div class="grow"><b>${a.title}</b><div class="muted small">${a.desc} · ${a.coins} 🌱</div>${!got && a.prog ? `<div class="bar" style="margin-top:6px;height:5px"><i style="width:${p * 100}%"></i></div>` : ''}</div></div>`;
  }).join('')}</div>`;
  el.querySelectorAll('canvas[data-pack]').forEach(cv => {
    const id = cv.dataset.pack;
    paint(cv, 58, 87, (c, t) => drawPack(c, 58, 87, id, t), cv.dataset.n !== '0');
  });
  el.querySelectorAll('[data-open]').forEach(b => b.onclick = () => openPackDialog(b.dataset.open));
  el.querySelectorAll('[data-claim]').forEach(b => b.onclick = () => {
    const r = claim(ms[+b.dataset.claim]);
    if (r?.pack) toast('🎴', `¡${tierOf(r.pack).label}!`, 'Ábrelo en «Tus sobres».');
    else if (r) toast('🌱', `+${r.coins} semillas`);
    render();
  });
}

// ================= Abrir sobre =================
const ease = x => x < 0.5 ? 4 * x * x * x : 1 - Math.pow(-2 * x + 2, 3) / 2;
function tween(ms, f) { return new Promise(res => { const t0 = performance.now(); const step = () => { const p = Math.min(1, (performance.now() - t0) / ms); f(ease(p)); p < 1 ? requestAnimationFrame(step) : res(); }; step(); }); }

function openPackDialog(tierId, preset) {
  const tier = tierOf(tierId), st = PACK_STYLE[tierId];
  const m = document.createElement('div');
  m.className = 'modal';
  m.innerHTML = `<div class="dialog"><h2 id="pt">${tier.label}</h2>
    <div class="stage" id="stage"><div class="glow" id="glow"></div>
      <div class="card3d" id="card"><canvas class="front"></canvas><canvas class="back"></canvas></div>
      <canvas class="packc" id="pk"></canvas><div class="grab" id="grab"></div><div class="hint" id="hint"></div></div>
    <div id="foot" style="width:100%;margin-top:10px"><p class="muted" style="margin:0">Desliza el dedo por la línea de puntos para abrirlo</p>
      <button class="btn ghost" id="tap" style="padding:8px;min-height:0;font-size:14px;color:var(--accent)">o toca aquí</button></div></div>`;
  document.body.appendChild(m);
  const stage = m.querySelector('#stage'), cardEl = m.querySelector('#card'), pk = m.querySelector('#pk'), grab = m.querySelector('#grab'), hint = m.querySelector('#hint');
  const S_ = { tear: preset?.tear ?? 0, fly: 0, rise: 0, flip: 0 };
  let result = null, opening = false;
  // El lienzo del sobre tiene margen arriba y a los lados para que la tira pueda salir volando
  paint(pk, 330, 315 + 240, (c, t) => { c.translate(60, 240); drawPack(c, 210, 315, tierId, t, S_.tear, S_.fly); }, true);
  const backP = paint(cardEl.querySelector('.back'), 176, 250, (c) => drawCardBack(c, 176, st.accent), false);
  let frontP = null;
  const lk = look();
  const layout = () => {
    const rise = S_.rise, flip = S_.flip;
    const ty = flip > 0 ? -150 + (-40 + 150) * flip : -150 * rise;
    const sc = 1 + 0.12 * flip;
    cardEl.style.transform = `perspective(900px) translateY(${ty}px) rotateY(${180 * (1 - flip)}deg) scale(${sc})`;
    const drop = Math.max(0, Math.min(1, (rise - 0.45) / 0.55)) * 260;
    pk.style.transform = `translateY(${drop}px)`;
    pk.style.opacity = 1 - Math.max(0, Math.min(1, (rise - 0.55) / 0.45));
    grab.style.display = opening ? 'none' : 'block';
    hint.style.display = (result || S_.tear > 0.05 || preset) ? 'none' : 'block';
  };
  // Mano de pista
  let hintRaf;
  const hintLoop = () => { const p = (performance.now() % 1500) / 1500, e = ease(p); hint.style.left = `calc(50% - 11px + ${210 * (e - 0.5) * 0.85}px)`; hint.style.opacity = 1 - e * 0.6; hintRaf = requestAnimationFrame(hintLoop); };
  hintLoop();
  layout();
  const close = () => { cancelAnimationFrame(hintRaf); m.remove(); render(); };
  async function finish() {
    if (opening || result) return;
    opening = true;
    const t0 = S_.tear;
    await tween(180, p => { S_.tear = t0 + (1 - t0) * p; });
    result = preset?.result || openPack(tierId);
    if (!result) { close(); return; }
    const fc = cardEl.querySelector('.front');
    if (result.item) frontP = paint(fc, 176, 250, (c, t) => drawCard(c, 176, result.item, lk, t, bobAt(t)), true);
    else frontP = paint(fc, 176, 250, (c) => drawCardBack(c, 176, 0xFF9BE7C4), false);
    tween(450, p => { S_.fly = p; });
    await tween(1100, p => { S_.rise = p; layout(); });
    let shown = false;
    await tween(650, p => { S_.flip = p; layout(); if (p > 0.5 && !shown) { shown = true; reveal(); } });
  }
  function reveal() {
    const r = result, col = css(r.rarity.color);
    m.querySelector('#pt').innerHTML = r.item ? `<span style="color:${col}">¡${r.rarity.label}!</span>` : '¡Colección completa!';
    const g = m.querySelector('#glow');
    g.style.background = `radial-gradient(circle at 50% 45%, ${css(withAf(r.rarity.color, 0.55))}, transparent 60%)`; g.style.opacity = 1;
    const foot = m.querySelector('#foot');
    if (r.item) {
      foot.innerHTML = `<p class="muted" style="margin:0 0 12px">${KIND_NAMES[r.item.kind]} · ya es tuyo</p><button class="btn" id="eq">Equipar</button><button class="btn ghost" id="keep">Guardar</button>`;
      foot.querySelector('#eq').onclick = () => { equip(r.item); close(); toast('✨', `${r.item.name} equipado`); };
      foot.querySelector('#keep').onclick = close;
    } else {
      foot.innerHTML = `<p class="muted" style="margin:0 0 12px">Ya tienes todo lo de esta rareza: te llevas ${r.coins} semillas 🌱.</p><button class="btn" id="ok">Genial</button>`;
      foot.querySelector('#ok').onclick = close;
    }
  }
  m.querySelector('#tap').onclick = finish;
  // Rasgar con el dedo
  let lastX = null;
  grab.addEventListener('pointerdown', e => { if (!opening) { lastX = e.clientX; grab.setPointerCapture(e.pointerId); } });
  grab.addEventListener('pointermove', e => {
    if (lastX === null || opening) return;
    const dx = e.clientX - lastX; lastX = e.clientX;
    S_.tear = Math.max(S_.tear, Math.min(1, S_.tear + Math.abs(dx) / 210));
    layout();
    if (S_.tear > 0.9) finish();
  });
  const up = () => { lastX = null; };
  grab.addEventListener('pointerup', up); grab.addEventListener('pointercancel', up);
  if (preset?.reveal) { (async () => { result = preset.result; const fc = cardEl.querySelector('.front'); paint(fc, 176, 250, (c, t) => drawCard(c, 176, result.item, lk, t, bobAt(t)), true); S_.tear = 1; S_.fly = 1; S_.rise = 1; S_.flip = 1; layout(); reveal(); })(); }
  return m;
}

// ================= Apps =================
function renderApps() {
  const base = location.origin + location.pathname;
  const notAdded = KNOWN_APPS.filter(([n]) => !appByName(n));
  $app.innerHTML = `<div class="top"><h1>Apps</h1>${pills()}</div>
  <div class="sec" style="margin-top:6px">Apps limitadas</div>
  <div class="card">${S.apps.length ? S.apps.map((a, i) => `<div class="app-row"><div class="app-ico" style="background:${appColor(a.name)}">${initial(a.name)}</div>
    <div class="grow"><b>${esc(a.name)}</b><div class="muted small">${a.limit} ${a.limit === 1 ? 'apertura' : 'aperturas'} al día</div></div>
    <div class="stepper"><button data-dec="${i}" aria-label="Menos">−</button><span>${a.limit}</span><button data-inc="${i}" aria-label="Más">+</button></div>
    <button class="sbtn soft" data-del="${i}" aria-label="Quitar" style="padding:9px 12px">✕</button></div>`).join('')
    : '<p class="muted" style="margin:0">Todavía no limitas ninguna app. Añade alguna aquí abajo.</p>'}</div>
  <div class="sec">Añadir app</div>
  <div class="card"><div class="row" style="flex-wrap:wrap;gap:8px">${notAdded.map(([n]) => `<button class="chip" data-add="${esc(n)}">+ ${esc(n)}</button>`).join('')}</div>
    <details style="margin-top:14px"><summary>Otra app</summary>
      <p class="muted small">Escribe su nombre tal cual y su enlace para abrirla (por ejemplo <b>duolingo://</b>). Si no sabes el enlace, búscalo como «nombre de la app URL scheme iOS».</p>
      <input id="cn" type="text" placeholder="Nombre de la app"><input id="cs" type="text" placeholder="Enlace, p. ej. duolingo://" style="margin-top:8px" autocapitalize="off" autocorrect="off">
      <button class="btn soft" id="cadd" style="margin-top:10px">Añadir</button></details></div>
  <div class="sec">Activar en el iPhone</div>
  <div class="card">
    <p style="margin-top:0">Pausa usa la app <b>Atajos</b> (viene con el iPhone) para saltar antes que tus apps. Se hace una sola vez:</p>
    <details open><summary>1. Atajo «Pausa Pase»</summary>
      <div class="step"><b class="n">a</b><div>En Atajos, pulsa <b>+</b> y llámalo exactamente <b>Pausa Pase</b>.</div></div>
      <div class="step"><b class="n">b</b><div>Añade la acción <b>Texto</b> y dentro pon la variable <b>Fecha actual</b>.</div></div>
      <div class="step"><b class="n">c</b><div>Añade <b>Guardar archivo</b>: desactiva «Preguntar dónde guardar», escribe en la ruta <b>pausa.txt</b> y activa <b>Sobrescribir si existe</b>.</div></div>
      <div class="step"><b class="n">d</b><div>Añade <b>Abrir URL</b> y pon la variable <b>Entrada del atajo</b>. En los detalles del atajo (ⓘ) activa que reciba <b>Texto</b>.</div></div>
    </details>
    <details style="margin-top:12px"><summary>2. Atajo «Pausa Puerta»</summary>
      <div class="step"><b class="n">a</b><div>Crea otro atajo llamado <b>Pausa Puerta</b> que reciba <b>Texto</b>.</div></div>
      <div class="step"><b class="n">b</b><div>Añade <b>Obtener archivo</b> de la carpeta Atajos con la ruta <b>pausa.txt</b> y desactiva «Error si no se encuentra».</div></div>
      <div class="step"><b class="n">c</b><div>Añade <b>Obtener tiempo entre fechas</b>: entre <b>Archivo</b> y <b>Fecha actual</b>, en <b>segundos</b>.</div></div>
      <div class="step"><b class="n">d</b><div>Añade <b>Si</b>: «Tiempo entre fechas» <b>es menor que 15</b> → dentro, <b>Detener este atajo</b>.</div></div>
      <div class="step"><b class="n">e</b><div>Debajo del «Fin del Si», añade <b>Abrir URL</b> con esta dirección y, justo al final, la variable <b>Entrada del atajo</b>:</div></div>
      <code class="code" id="gurl">${esc(base)}?app=</code><button class="sbtn soft" id="copy">Copiar dirección</button>
    </details>
    <details style="margin-top:12px"><summary>3. Una automatización por cada app</summary>
      <div class="step"><b class="n">a</b><div>En Atajos ve a <b>Automatización</b> → <b>+</b> → <b>App</b>.</div></div>
      <div class="step"><b class="n">b</b><div>Elige la app (p. ej. Instagram), marca <b>Se abre</b> y elige <b>Ejecutar inmediatamente</b>.</div></div>
      <div class="step"><b class="n">c</b><div>Acciones: <b>Texto</b> con el nombre tal como aparece en Pausa (p. ej. <b>Instagram</b>) y después <b>Ejecutar atajo</b> → <b>Pausa Puerta</b> con ese texto como entrada.</div></div>
    </details>
    <p class="muted small" style="margin-bottom:0">Cuando abras la app, saltará Pausa. Si pulsas «Abrir», Pausa llama a «Pausa Pase», que apunta la hora y abre la app: durante 15 segundos la puerta te deja pasar. La primera vez Safari preguntará si quieres abrir Atajos: di que sí.</p>
  </div>
  ${S.apps.length ? `<button class="btn soft" id="test">Probar la pantalla de aperturas</button>` : ''}`;
  const mut = f => { f(); save(); render(); };
  $app.querySelectorAll('[data-inc]').forEach(b => b.onclick = () => mut(() => { const a = S.apps[+b.dataset.inc]; a.limit = Math.min(50, a.limit + 1); }));
  $app.querySelectorAll('[data-dec]').forEach(b => b.onclick = () => mut(() => { const a = S.apps[+b.dataset.dec]; a.limit = Math.max(1, a.limit - 1); }));
  $app.querySelectorAll('[data-del]').forEach(b => b.onclick = () => mut(() => S.apps.splice(+b.dataset.del, 1)));
  $app.querySelectorAll('[data-add]').forEach(b => b.onclick = () => mut(() => S.apps.push({ name: b.dataset.add, scheme: schemeFor(b.dataset.add), limit: 5 })));
  $app.querySelector('#cadd').onclick = () => {
    const n = $app.querySelector('#cn').value.trim(), s = $app.querySelector('#cs').value.trim();
    if (!n) return toast('✍️', 'Escribe el nombre de la app');
    if (appByName(n)) return toast('👀', 'Esa app ya está en la lista');
    mut(() => S.apps.push({ name: n.slice(0, 24), scheme: s || schemeFor(n), limit: 5 }));
  };
  $app.querySelector('#copy').onclick = async () => {
    try { await navigator.clipboard.writeText(base + '?app='); toast('📋', 'Dirección copiada'); }
    catch (e) { toast('📋', 'Mantén pulsada la dirección para copiarla'); }
  };
  const tb = $app.querySelector('#test');
  if (tb) tb.onclick = () => { gateApp = S.apps[0].name; gateTest = true; render(); scrollTo(0, 0); };
}

// ================= Ajustes =================
function renderAjustes() {
  $app.innerHTML = `<div class="top"><h1>Ajustes</h1>${pills()}</div>
  <div class="card"><b>Copia de seguridad</b><p class="muted small">Tus datos se guardan solo en este iPhone, dentro de Safari. Copia este código de vez en cuando para no perderlos.</p>
    <button class="btn soft" id="exp">Copiar mi código</button>
    <textarea id="imp" rows="3" placeholder="Pega aquí un código para recuperar tus datos" style="margin-top:10px"></textarea>
    <button class="btn soft" id="impb" style="margin-top:8px">Recuperar datos</button></div>
  <div class="card"><b>Empezar de cero</b><p class="muted small">Borra apps, aperturas, semillas y cosméticos.</p><button class="btn soft" id="reset" style="color:var(--danger)">Borrar todo</button></div>
  ${storageOk ? '' : '<div class="card" style="color:var(--warn)">Safari no deja guardar datos (¿modo privado?). Pausa funcionará, pero se olvidará de todo al cerrarla.</div>'}
  <p class="muted small" style="text-align:center">Pausa 1.0 para iPhone · todos tus datos se quedan en este móvil</p>`;
  $app.querySelector('#exp').onclick = async () => {
    const code = btoa(unescape(encodeURIComponent(JSON.stringify(S))));
    try { await navigator.clipboard.writeText(code); toast('📋', 'Código copiado', 'Guárdalo en Notas, por ejemplo.'); }
    catch (e) { $app.querySelector('#imp').value = code; toast('📋', 'Mantén pulsado el código para copiarlo'); }
  };
  $app.querySelector('#impb').onclick = () => {
    try { const d = JSON.parse(decodeURIComponent(escape(atob($app.querySelector('#imp').value.trim())))); if (!d || !d.days) throw 0; S = Object.assign(fresh(), d); save(); toast('✅', 'Datos recuperados'); render(); }
    catch (e) { toast('⚠️', 'Ese código no es válido'); }
  };
  let armed = false;
  $app.querySelector('#reset').onclick = e => {
    if (!armed) { armed = true; e.target.textContent = 'Pulsa otra vez para borrarlo todo'; return; }
    S = fresh(); save(); tab = 'hoy'; render();
  };
}

// ================= Pantalla de aperturas =================
const params = new URLSearchParams(location.search);
let gateApp = params.get('app'), gateTest = false;
if (gateApp !== null) {
  history.replaceState(null, '', location.pathname);
  gateApp = gateApp.trim() || null;
}
function renderGate() {
  let a = appByName(gateApp);
  if (!a) { a = { name: gateApp.slice(0, 24), scheme: schemeFor(gateApp), limit: 5 }; S.apps.push(a); save(); }
  const left = remaining(a), ps = petState();
  const done = () => { gateApp = null; gateTest = false; tab = 'hoy'; render(); scrollTo(0, 0); };
  $app.innerHTML = `<div class="gate">
    <div class="ring"><canvas id="pet"></canvas></div>
    ${left > 0 ? `<h1 style="font-size:30px">¿Abrir ${esc(a.name)}?</h1>
      <div class="big" style="color:var(--accent);font-size:96px;margin:18px 0 4px">${left}</div>
      <div class="muted" style="font-size:18px">${left === 1 ? 'apertura restante hoy' : 'aperturas restantes hoy'}</div>
      <div class="dots" style="justify-content:center;margin:18px 0">${Array.from({ length: Math.min(a.limit, 12) }, (_, i) => `<i style="width:14px;height:14px" class="${i < left ? '' : 'off'}"></i>`).join('')}</div>
      <p class="muted" style="max-width:320px">Si renuncias, ${esc(S.name)} se pone contento y avanzas en tus misiones.</p>
      <div style="width:100%;max-width:400px;margin-top:auto;padding-top:24px">
        <button class="btn" id="open">Abrir ${esc(a.name)}</button>
        <button class="btn ghost" id="back">Mejor no</button></div>`
    : `<h1 style="font-size:28px">Se acabaron las aperturas de ${esc(a.name)} por hoy</h1>
      <p class="muted" style="font-size:17px;max-width:330px">Mañana vuelves a tener ${a.limit}. ${esc(S.name)} te lo agradece.</p>
      <div style="width:100%;max-width:400px;margin-top:auto;padding-top:24px"><button class="btn" id="back">Vale</button></div>`}
    ${gateTest ? '<p class="muted small">Modo prueba: no se cuenta nada.</p>' : ''}
  </div>`;
  petCanvas($app.querySelector('#pet'), 150, left > 0 ? ps.mood : SICK, look());
  const ob = $app.querySelector('#open');
  if (ob) ob.onclick = () => {
    if (gateTest) { toast('🧪', 'Aquí se abriría ' + a.name); return done(); }
    if (!a.scheme) { toast('⚠️', `Falta el enlace de ${a.name}`, 'Añádelo en la pestaña Apps.'); return; }
    dayW().opens.push({ a: a.name, t: Date.now() }); save();
    location.href = `shortcuts://run-shortcut?name=${encodeURIComponent('Pausa Pase')}&input=text&text=${encodeURIComponent(a.scheme)}`;
    setTimeout(done, 800);
  };
  $app.querySelector('#back').onclick = () => {
    if (left > 0 && !gateTest) { dayW().backs.push({ a: a.name, t: Date.now() }); save(); toast('💚', `¡Bien hecho!`, `${S.name} está orgulloso de ti.`); }
    done();
  };
}

// ================= Inicio =================
if (!S.welcomed) {
  S.welcomed = true; save();
  setTimeout(() => toast('🎁', `Bienvenido a Pausa`, `Tienes 150 semillas y un sobre de plata de regalo para ${S.name}.`), 400);
}
window.Pausa = { get S() { return S; }, set S(v) { S = v; save(); render(); }, render, openPackDialog, go(t, sec, kind) { tab = t; if (sec !== undefined) loomySec = sec; if (kind) shopKind = kind; render(); }, gate(n) { gateApp = n; render(); } };
render();
requestAnimationFrame(loop);
}
