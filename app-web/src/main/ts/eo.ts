// @ts-nocheck
/* eslint-disable */
/**
 * Eaglercraft Online's side of the page: accounts (from the launcher, or Java and Offline accounts of this browser),
 * Regions and Top servers, Realms (the public list, and hosting through the Realms hub) and the Chromium tag. The same
 * code as the 26.3 Rust game's page; the game calls the functions on globalThis (eaglercraft.app.web.WebEoPage), with text
 * in and out. Only our own servers: eaglercraft.online, the Realms hub and the two Wisp regions.
 */
const log = (level, text) => console.info(`Eaglercraft Online ${level}: ${text}`);

// ---- Accounts ----
(() => {

const LAUNCHERS = ['https://eaglercraft.online', 'https://www.eaglercraft.online', 'https://eaglercraftonline.com',
  'https://www.eaglercraftonline.com', 'https://chromiumclient.com', 'https://www.chromiumclient.com'];
const API = 'https://eaglercraft.online/api';
const KEY = 'eaglercraftonline.accounts', ACTIVE = 'eaglercraftonline.account.active';

let rev = 1;
// The account the game plays as: {kind: 'default'|'offline'|'java', name, uuid, token, slim, skin, cape}
let current = null;
// In the launcher: the launcher's account, used whenever no account of this game is chosen.
let launcherAccount = null;
const bump = () => { rev++; };

// ---- The launcher ----
const launcherOrigin = (() => {
  if (window.parent === window) return null;
  try {
    const o = location.ancestorOrigins && location.ancestorOrigins.length ? location.ancestorOrigins[0] : '';
    return LAUNCHERS.includes(o) ? o : null;
  } catch (_) { return null; }
})();

function bytesOf(dataUrl) {
  const m = /^data:image\/png;base64,([A-Za-z0-9+/=]+)$/.exec(String(dataUrl || ''));
  if (!m) return null;
  const bin = atob(m[1]);
  const out = new Uint8Array(bin.length);
  for (let i = 0; i < bin.length; i++) out[i] = bin.charCodeAt(i);
  return out;
}

if (launcherOrigin) {
  window.addEventListener('message', event => {
    if (event.source !== window.parent || event.origin !== launcherOrigin) return;
    const d = event.data;
    if (!d || d.type !== 'eo:account' || !d.account) return;
    const a = d.account;
    const kind = a.kind === 'java' || a.kind === 'offline' ? a.kind : 'default';
    const name = String(a.name || '').replace(/[^A-Za-z0-9_]/g, '').slice(0, 16);
    launcherAccount = {
      kind, name,
      uuid: String(a.uuid || '').replace(/-/g, ''),
      token: kind === 'java' && d.token ? String(d.token) : '',
      expires: +d.expires || 0,
      slim: d.model === 'slim',
      skin: bytesOf(d.skin),
      cape: bytesOf(d.cape),
    };
    log('INFO', `account from the launcher: ${kind} ${name}${launcherAccount.token ? ' (signed in)' : ''}`);
    if (!activeId()) { current = launcherAccount; bump(); }
  });
  const ask = () => window.parent.postMessage({type: 'eo:account:get'}, launcherOrigin);
  ask();
  // a Java session runs out after a day: ask again well before
  setInterval(() => { if (launcherAccount && launcherAccount.kind === 'java') ask(); }, 6 * 3600 * 1000);
}

// ---- This browser's own accounts (outside the launcher) ----
function list() {
  try { const l = JSON.parse(localStorage.getItem(KEY) || '[]'); return Array.isArray(l) ? l.filter(a => a && (a.kind === 'java' || a.kind === 'offline')) : []; } catch (_) { return []; }
}
function save(l) { try { localStorage.setItem(KEY, JSON.stringify(l)); } catch (_) {} }
// Inside the launcher its account is the one in use: an account of this browser's own never replaces it.
function activeId() { if (launcherOrigin) return ''; try { return localStorage.getItem(ACTIVE) || ''; } catch (_) { return ''; } }
function setActive(id) { try { if (id) localStorage.setItem(ACTIVE, id); else localStorage.removeItem(ACTIVE); } catch (_) {} }

const sessions = new Map(); // account id -> {token, expires}
const skins = new Map(); // Java name -> {skin, slim}

async function api(path, body) {
  const r = await fetch(API + path, body === undefined ? {} : {
    method: 'POST', headers: {'Content-Type': 'application/json'}, body: JSON.stringify(body),
  });
  return r.json().catch(() => ({ok: false, error: `The account server answered ${r.status}.`}));
}

async function javaSkin(name) {
  if (skins.has(name)) return skins.get(name);
  try {
    const r = await api(`/mcskin?name=${encodeURIComponent(name)}`);
    if (!r.ok || !r.skin) return null;
    let png = bytesOf(r.skin);
    if (!png) {
      const got = await fetch(new URL(r.skin, 'https://eaglercraft.online/').href);
      png = got.ok ? new Uint8Array(await got.arrayBuffer()) : null;
    }
    const s = png ? {skin: png, slim: r.model === 'slim'} : null;
    if (s) skins.set(name, s);
    return s;
  } catch (_) { return null; }
}

// The session for a saved Java account, renewed through the account server with the account's own sign-in.
async function renew(a) {
  const r = await api('/msauth/java/refresh', {refresh: a.refresh});
  if (!r.ok) throw new Error(r.error || 'Microsoft sign-in ended. Sign in with Java again.');
  sessions.set(a.id, {token: r.token, expires: r.expires});
  const l = list(), i = l.findIndex(x => x.id === a.id);
  if (i >= 0) { l[i].refresh = r.refresh || l[i].refresh; l[i].name = r.name || l[i].name; save(l); }
}

let localError = '';
async function useLocal() {
  // an account chosen in this game (Java or Offline) comes first; otherwise the launcher's
  const a = list().find(x => x.id === activeId());
  if (!a) { current = launcherAccount; bump(); return; }
  if (a.kind === 'offline') {
    current = {kind: 'offline', name: a.name, uuid: '', token: '', slim: false, skin: null, cape: null};
    bump();
    return;
  }
  try {
    const s = sessions.get(a.id);
    if (!s || s.expires < Date.now() + 10 * 60 * 1000) await renew(a);
    localError = '';
  } catch (error) {
    localError = error.message;
    log('WARN', `Java session for ${a.name}: ${error.message}`);
  }
  const s = sessions.get(a.id), skin = await javaSkin(a.name);
  current = {kind: 'java', name: a.name, uuid: a.uuid, token: s ? s.token : '', slim: !!skin?.slim, skin: skin?.skin || null, cape: null};
  bump();
}

// ---- Java sign-in with microsoft.com/link ----
let sign = {state: 'idle'};
async function javaStart() {
  const run = sign = {state: 'starting'};
  try {
    const d = await api('/msauth/start', {kind: 'java'});
    if (run !== sign) return;
    if (!d.ok) { sign = {state: 'error', error: d.error || 'Could not start the sign-in.'}; return; }
    sign = {state: 'code', code: d.code, url: d.url || 'https://www.microsoft.com/link', device: d.device};
    const until = d.expires || Date.now() + 900000;
    while (sign === run || sign.device === d.device) {
      await new Promise(r => setTimeout(r, Math.max(2, d.interval || 5) * 1000));
      if (sign.device !== d.device) return;
      if (Date.now() > until) { sign = {state: 'error', error: 'The code ran out. Try again.'}; return; }
      const p = await api('/msauth/poll', {kind: 'java', device: d.device});
      if (sign.device !== d.device) return;
      if (p.pending) continue;
      if (!p.ok || !p.account) { sign = {state: 'error', error: p.error || 'Microsoft sign-in failed.'}; return; }
      const a = {id: p.account.id, kind: 'java', name: p.account.name, uuid: p.account.uuid, refresh: p.account.refresh, added: Date.now()};
      save([...list().filter(x => x.id !== a.id), a]);
      if (p.session) sessions.set(a.id, {token: p.session.token, expires: p.session.expires});
      setActive(a.id);
      sign = {state: 'done', name: a.name};
      useLocal();
      return;
    }
  } catch (error) {
    if (run === sign) sign = {state: 'error', error: 'Could not reach the account server.'};
  }
}

// ---- What the game calls ----
globalThis.eoInLauncher = () => !!launcherOrigin;
globalThis.eoOpenLauncher = page => {
  if (!launcherOrigin) return;
  window.parent.postMessage({type: page === 'wardrobe' ? 'eo:wardrobe:open' : 'eo:accounts:open'}, launcherOrigin);
};
globalThis.eoAccountRev = () => String(rev);
// kind, name, uuid (no dashes), token, slim, error
globalThis.eoAccountCurrent = () => current
  ? [current.kind, current.name, current.uuid || '', current.token || '', current.slim ? '1' : '0', localError].join('\t')
  : ['default', '', '', '', '0', ''].join('\t');
globalThis.eoAccountSkin = () => current?.skin || undefined;
globalThis.eoAccountCape = () => current?.cape || undefined;
globalThis.eoAccountsList = () => list().map(a => [a.id, a.kind, a.name, a.id === activeId() ? '1' : '0'].join('\t')).join('\n');
globalThis.eoAccountUse = id => { if (list().some(a => a.id === id)) { setActive(id); useLocal(); } };
globalThis.eoAccountUseProfile = () => { setActive(''); useLocal(); };
globalThis.eoAccountRemove = id => {
  save(list().filter(a => a.id !== id));
  sessions.delete(id);
  if (activeId() === id) { setActive(''); useLocal(); }
};
globalThis.eoAccountOffline = name => {
  name = String(name || '').trim();
  if (!/^[A-Za-z0-9_]{3,16}$/.test(name)) return 'Names are 3 to 16 letters, numbers or _';
  const a = {id: `offline:${name.toLowerCase()}`, kind: 'offline', name, added: Date.now()};
  save([...list().filter(x => x.id !== a.id), a]);
  setActive(a.id);
  useLocal();
  return '';
};
globalThis.eoJavaStart = () => { javaStart(); };
globalThis.eoJavaCancel = () => { sign = {state: 'idle'}; };
const signInUrl = () => sign.state === 'code' ? `${sign.url}${sign.url.includes('?') ? '&' : '?'}otc=${encodeURIComponent(sign.code)}` : '';
globalThis.eoJavaOpen = () => { const url = signInUrl(); if (/^https:\/\//.test(url)) window.open(url, '_blank', 'noopener'); };
globalThis.eoJavaCopy = () => { if (sign.state === 'code') navigator.clipboard?.writeText(sign.code).catch(() => {}); };
globalThis.eoJavaState = () => {
  switch (sign.state) {
    case 'code': return ['code', sign.code, sign.url].join('\t');
    case 'done': return ['done', sign.name].join('\t');
    case 'error': return ['error', sign.error].join('\t');
    default: return sign.state;
  }
};
useLocal();
setInterval(() => { if (activeId() && current && current.kind === 'java') useLocal(); }, 30 * 60 * 1000);
// An online-mode server's join: the account server passes it to Minecraft's session service, which a page can't reach.
const joins = new Map();
let nextJoin = 1;
globalThis.eoJoinStart = body => {
  const id = nextJoin++;
  joins.set(id, '');
  fetch('https://eaglercraft.online/api/mc/join', {method: 'POST', headers: {'Content-Type': 'application/json'}, body})
    .then(r => r.json()).then(r => joins.set(id, `${r.status || 0}\t${r.body || ''}`)).catch(() => joins.set(id, '0\t'));
  return String(id);
};
globalThis.eoJoinState = id => { const s = joins.get(+id) ?? '0\t'; if (s) joins.delete(+id); return s; };
})();

// ---- Regions and Top servers ----
(() => {
const REGIONS = [
  {id: 'nae', name: 'New York (NAE)', url: 'wss://140-82-13-220.sslip.io/'},
  {id: 'naw', name: 'Los Angeles (NAW)', url: 'wss://149-28-90-55.sslip.io/'},
];
const WISP_KEY = 'eaglercraftonline.wisp.url';
const norm = url => String(url || '').trim().toLowerCase().replace(/\/+$/, '');
const valid = url => /^wss?:\/\/[^\s/]+/i.test(url);
function wispUrl() {
  try { const url = localStorage.getItem(WISP_KEY); if (url && valid(url)) return url; } catch (_) {}
  return REGIONS[0].url;
}
const regionName = url => REGIONS.find(r => norm(r.url) === norm(url))?.name || 'Custom Wisp';

globalThis.eoRegionList = () => REGIONS.map(r => [r.id, r.name, r.url, '-'].join('\t')).join('\n');
globalThis.eoWispGet = wispUrl;
globalThis.eoWispSet = text => {
  const url = String(text || '').trim();
  if (!valid(url) || url.length < 8) return 'A Wisp server starts with wss://';
  try { localStorage.setItem(WISP_KEY, url); } catch (_) {}
  return '';
};
// Top servers (chosen in the panel): the last copy is kept for when the site can't be reached.
const TOP_KEY = 'eaglercraftonline.topServers';
let top = [];
try { const kept = JSON.parse(localStorage.getItem(TOP_KEY) || 'null'); if (Array.isArray(kept)) top = kept; } catch (_) {}
fetch('https://eaglercraft.online/api/servers', {credentials: 'omit', cache: 'no-cache'}).then(r => r.json()).then(d => {
  if (!Array.isArray(d?.servers)) return;
  top = d.servers;
  try { localStorage.setItem(TOP_KEY, JSON.stringify(top)); } catch (_) {}
}).catch(() => {});
// "name<TAB>address" per line.
globalThis.eoTopServers = () => {
  const now = Date.now();
  return top.filter(s => s && s.addr && !s.banned && !(s.until && s.until < now) && !(s.start && s.start > now)).slice(0, 24)
    .map(s => `${String(s.name || s.addr).replace(/[\n\t]/g, ' ').slice(0, 40)}\t${String(s.addr).replace(/\s/g, '').slice(0, 200)}`).join('\n');
};
})();

// ---- Realms ----
(() => {
// What realms.js calls the engine: here a queue between this page and the game's Java side (eaglercraft.client.eo.RealmHost).
//   to the game: [2 open | 3 data | 4 close][guest u32 BE][bytes]; from it: eoGuestSend(guest, bytes), eoGuestEnd(guest)
const inbox = [];
const outbox = new Map(); // guest -> chunks, or null once it ended
let nextGuest = 1, world = null, scene = false;
const toGame = (kind, guest, data) => {
  const m = new Uint8Array(5 + (data?.length || 0));
  m[0] = kind; new DataView(m.buffer).setUint32(1, guest); if (data) m.set(data, 5);
  inbox.push(m);
};
const engine = {
  chromium_realm_world: () => world?.mode || '',
  chromium_realm_publish: secure => { if (world) world.published = {secure}; },
  chromium_realm_unpublish: () => { if (world) world.published = null; },
  chromium_peer_hosting: () => !!world?.published && world.ready,
  chromium_peer_accept: () => { const id = nextGuest++; outbox.set(id, []); toGame(2, id); return id; },
  chromium_peer_push: (id, data) => { if (!outbox.has(id)) return false; toGame(3, id, data); return true; },
  chromium_peer_close: id => { if (outbox.delete(id)) toGame(4, id); },
  chromium_peer_take: (id, max) => {
    const q = outbox.get(id);
    if (q === undefined || (q.ended && !q.length)) return undefined;
    let size = 0, n = 0;
    while (n < q.length && (n === 0 || size + q[n].length <= max)) size += q[n++].length;
    const out = new Uint8Array(size); let at = 0;
    for (const part of q.splice(0, n)) { out.set(part, at); at += part.length; }
    return out;
  },
  chromium_realm_scene: () => scene,
};
// The game, each tick: the world's mode ('' for none), whether it takes guests, whether no menu is open over it.
globalThis.eoWorld = (mode, ready, clear) => {
  if (!mode) world = null;
  else { world ||= {published: null}; world.mode = mode; world.ready = !!ready; }
  scene = !!clear && !!world;
  return world?.published ? (world.published.secure ? 'secure' : 'open') : '';
};
globalThis.eoGuestNext = () => inbox.shift();
globalThis.eoGuestSend = (id, bytes) => { outbox.get(id)?.push(new Uint8Array(bytes)); };
globalThis.eoGuestEnd = id => { const q = outbox.get(+id); if (q) q.ended = true; };
const API = 'https://eaglercraft.online';
const HUB = 'wss://hub.eaglerhost.xyz/realm';
const DOMAIN = 'eaglerhost.xyz';
const PROTOCOL = 777, VERSION = '26.3';


// ---- The public list ----
const list = {at: 0, text: '', loading: false};
globalThis.eoRealmsList = now => {
  if (!list.loading && (now || Date.now() - list.at > 15000)) {
    list.loading = true;
    fetch(`${API}/api/realms`, {credentials: 'omit', cache: 'no-store'})
      .then(r => r.json())
      .then(d => {
        list.text = (d?.realms || []).map(r => [r.code, r.version, r.mode, r.players | 0, r.max | 0, r.secure ? 1 : 0,
          /^[A-Za-z0-9+/]{4096}$/.test(r.icon || '') ? r.icon : ''].join('\t')).join('\n');
      })
      .catch(() => {})
      .finally(() => { list.at = Date.now(); list.loading = false; });
  }
  return list.text;
};

// ---- Hosting ----
let host = null; // {ws, code, isPublic, secure, streams: Map(hubStream -> pipeId), timer, error}
let lastError = '', starting = false;

function frame(type, stream, data = new Uint8Array(0)) {
  const f = new Uint8Array(9 + data.length), dv = new DataView(f.buffer);
  f[0] = type; dv.setUint32(1, stream >>> 0); dv.setUint32(5, data.length); f.set(data, 9);
  return f;
}
const json = value => new TextEncoder().encode(JSON.stringify(value));

function send(f) { if (host?.ws?.readyState === 1) host.ws.send(f); }

function closeStream(stream, tellHub) {
  const id = host?.streams.get(stream);
  if (id === undefined) return;
  host.streams.delete(stream);
  try { engine.chromium_peer_close(id); } catch (_) {}
  if (tellHub) send(frame(4, stream));
}

function stop(reason) {
  const h = host;
  if (!h) return;
  host = null;
  clearInterval(h.timer);
  for (const id of h.streams.values()) { try { engine.chromium_peer_close(id); } catch (_) {} }
  try { h.ws.close(); } catch (_) {}
  try { engine.chromium_realm_unpublish(); } catch (_) {}
  lastError = reason || '';
  log('INFO', `realm closed${reason ? `: ${reason}` : ''}`);
}

// Bytes the world wrote for each player, to the hub; players' bytes come in onmessage.
function pump() {
  if (!host) return;
  if (!engine.chromium_realm_world()) { stop('You left the world.'); return; }
  for (const [stream, id] of host.streams) {
    for (let n = 0; n < 64; n++) {
      const bytes = engine.chromium_peer_take(id, 256 << 10);
      if (bytes === undefined) { closeStream(stream, true); break; }
      if (!bytes.length) break;
      send(frame(3, stream, bytes));
    }
  }
  if (host.code && Date.now() - (host.info || 0) > 5000) {
    host.info = Date.now();
    send(frame(6, 0, json({players: host.streams.size + 1})));
  }
}

async function start(isPublic, secure) {
  if (host || starting) return;
  starting = true;
  try { await openRealm(isPublic, secure); } finally { starting = false; }
}
async function openRealm(isPublic, secure) {
  lastError = '';
  const mode = engine.chromium_realm_world();
  if (!mode) { lastError = 'Open a world first.'; return; }
  engine.chromium_realm_publish(secure);
  // the world opens to guests on the game's next frames
  for (let i = 0; i < 50 && !engine.chromium_peer_hosting(); i++) await new Promise(r => setTimeout(r, 100));
  if (!engine.chromium_peer_hosting()) { lastError = "The world couldn't be opened to players."; engine.chromium_realm_unpublish(); return; }
  let ws;
  try { ws = new WebSocket(HUB); } catch (_) { lastError = "Couldn't reach the Realms server."; engine.chromium_realm_unpublish(); return; }
  ws.binaryType = 'arraybuffer';
  host = {ws, code: '', isPublic, secure, streams: new Map(), timer: 0, info: 0};
  const opened = setTimeout(() => { if (host?.ws === ws && !host.code) stop("The Realms server didn't answer. Try again."); }, 10000);
  ws.onopen = () => {
    ws.send(frame(1, 0, json({public: isPublic, proto: PROTOCOL, version: VERSION, mode, max: 8, secure})));
  };
  let acc = new Uint8Array(0);
  ws.onmessage = event => {
    if (host?.ws !== ws) return;
    const data = new Uint8Array(event.data);
    const joined = new Uint8Array(acc.length + data.length);
    joined.set(acc); joined.set(data, acc.length); acc = joined;
    while (acc.length >= 9) {
      const dv = new DataView(acc.buffer, acc.byteOffset, acc.byteLength);
      const type = acc[0], stream = dv.getUint32(1), len = dv.getUint32(5);
      if (acc.length < 9 + len) break;
      const body = acc.slice(9, 9 + len);
      acc = acc.slice(9 + len);
      if (type === 5) {
        try { host.code = String(JSON.parse(new TextDecoder().decode(body)).code || '').toLowerCase(); } catch (_) {}
        clearTimeout(opened);
        log('INFO', `realm open: ${host.code}.${DOMAIN} (${isPublic ? 'public' : 'private'})`);
      } else if (type === 2) {
        const id = engine.chromium_peer_accept();
        if (!id) { send(frame(4, stream)); continue; }
        host.streams.set(stream, id);
      } else if (type === 3) {
        const id = host.streams.get(stream);
        if (id !== undefined && !engine.chromium_peer_push(id, body)) closeStream(stream, true);
      } else if (type === 4) {
        closeStream(stream, false);
      }
    }
  };
  ws.onclose = () => { if (host?.ws === ws) stop('The Realms server closed the connection.'); };
  ws.onerror = () => {};
  host.timer = setInterval(pump, 16);
}

// ---- For the game's Realms screens (crates/chromium-client/src/realm_host.rs) ----
globalThis.eoRealmStart = (isPublic, secure) => { start(!!isPublic, !!secure); };
globalThis.eoRealmHostClose = () => stop('');
// state (off, opening, open), code, players, public, secure, the last error
globalThis.eoRealmState = () => [
  host ? (host.code ? 'open' : 'opening') : starting ? 'opening' : 'off', host?.code || '', host ? host.streams.size + 1 : 0,
  host?.isPublic ? 1 : 0, host?.secure ? 1 : 0, lastError.replace(/[\t\n]/g, ' '),
].join('\t');
globalThis.eoCopy = text => { navigator.clipboard?.writeText(text).catch(() => {}); };

// The world's picture for the public list: 32x32 RGB from the middle of the screen, once per realm, 1.5 seconds
// after the host is back in the world with no menu open. Read right after a frame is drawn, while the canvas has it.
let clearSince = 0;
function picture() {
  if (!host?.isPublic || !host.code || host.icon) return;
  if (!engine.chromium_realm_scene()) { clearSince = 0; return; }
  clearSince ||= performance.now();
  if (performance.now() - clearSince < 1500) return;
  const canvas = document.querySelector('canvas');
  if (!canvas?.width) return;
  host.icon = true;
  // Above the hotbar and beside the hand.
  const side = Math.floor(Math.min(canvas.width, canvas.height) * 0.6);
  const small = Object.assign(document.createElement('canvas'), {width: 32, height: 32});
  const g = small.getContext('2d', {willReadFrequently: true});
  g.imageSmoothingQuality = 'high';
  g.drawImage(canvas, (canvas.width - side) / 2, (canvas.height - side) / 2.6, side, side, 0, 0, 32, 32);
  const rgba = g.getImageData(0, 0, 32, 32).data;
  // The canvas was already cleared for the next frame: try again.
  if (!rgba.some(v => v)) { host.icon = false; return; }
  const rgb = new Uint8Array(32 * 32 * 3);
  for (let i = 0; i < 1024; i++) rgb.set(rgba.subarray(i * 4, i * 4 + 3), i * 3);
  send(frame(6, 0, json({players: host.streams.size + 1, icon: btoa(String.fromCharCode(...rgb))})));
}

setInterval(() => { try { requestAnimationFrame(picture); } catch (error) { log('WARN', `realm picture: ${error}`); } }, 500);
})();

// ---- Chromium tag ----
(() => {
const API = 'https://eaglercraft.online';
const LAUNCHERS = ['https://eaglercraft.online', 'https://www.eaglercraft.online', 'https://eaglercraftonline.com',
  'https://www.eaglercraftonline.com', 'https://chromiumclient.com', 'https://www.chromiumclient.com'];
const EVERY = 30000, RETRY = 5000;
const S = {key: null, out: '', at: 0, wait: 0, busy: false, told: false};

const launcher = (() => {
  if (window.parent === window) return null;
  const o = location.ancestorOrigins?.[0] || '';
  return LAUNCHERS.includes(o) ? o : null;
})();
const waiting = new Map();
let next = 1;
if (launcher) {
  window.addEventListener('message', e => {
    if (e.source !== window.parent || e.origin !== launcher || e.data?.type !== 'eo:tag') return;
    waiting.get(e.data.id)?.({ok: true, here: Array.isArray(e.data.here) ? e.data.here : []});
    waiting.delete(e.data.id);
  });
}

function token() {
  try { const a = JSON.parse(localStorage.getItem('chromium.account.v1') || 'null'); return a?.token && a.user ? String(a.token) : ''; } catch (_) { return ''; }
}
const serverKey = addr => String(addr || '').trim().toLowerCase().replace(/^java:\/\//, '').replace(/\/+$/, '').replace(/:25565$/, '').slice(0, 64);
const realmCode = key => /^([a-z0-9]{1,8})\.eaglerhost\.xyz$/.exec(key)?.[1] || '';
// 5 bits of FNV-1a: there are only 900 word codes, so about 28 of them share each number
function hidden(code) {
  let h = 2166136261;
  for (let i = 0; i < code.length; i++) { h ^= code.charCodeAt(i); h = Math.imul(h, 16777619); }
  h ^= h >>> 12; h ^= h >>> 24;
  return `Realm #${(h & 31) + 1}`;
}
async function publicName(key) {
  const code = realmCode(key);
  if (!code) return key;
  try {
    const d = await (await fetch(`${API}/api/realms`, {credentials: 'omit', cache: 'no-store'})).json();
    return (d?.realms || []).some(r => String(r.code || '').toLowerCase() === code) ? key : hidden(code);
  } catch (_) { return hidden(code); }
}
async function post(server, name) {
  const mcName = /^[A-Za-z0-9_]{3,16}$/.test(name) ? name : undefined;
  const tok = token();
  if (tok) {
    const b = {presence: {state: 'playing', live: true, server: server || null, instance: null}, mcName};
    if (server) b.here = 1;
    const r = await fetch(`${API}/api/inbox`, {method: 'POST', credentials: 'omit', cache: 'no-store',
      headers: {'Content-Type': 'application/json', Authorization: `Bearer ${tok}`}, body: JSON.stringify(b)});
    return r.json();
  }
  const id = next++;
  return new Promise((resolve, reject) => {
    waiting.set(id, resolve);
    setTimeout(() => { if (waiting.delete(id)) reject(new Error('no answer')); }, 8000);
    window.parent.postMessage({type: 'eo:tag:get', id, server: server || null, name: mcName || null}, launcher);
  });
}

// The player's own logo: always there, since they play on this client. Its colour is the one the account server gave
// last, kept on this device.
const MINE = 'chromium.tag.v1';
function own(name) {
  let kind = '';
  try { kind = localStorage.getItem(MINE) || ''; } catch (_) { /* no storage: gray */ }
  return /^\w{2,16}$/.test(name) ? `${name.toLowerCase()}:${kind === 'owner' || kind === 'media' ? kind : 'player'}` : '';
}
function withOwn(out, name) {
  const mine = own(name), at = mine.slice(0, mine.indexOf(':') + 1);
  if (!mine) return out;
  const said = out.split('\n').find(line => line.startsWith(at));
  if (said) {
    if (said !== mine) try { localStorage.setItem(MINE, said.slice(at.length)); } catch (_) { /* no storage */ }
    return out;
  }
  return out ? `${out}\n${mine}` : mine;
}

// server address (or empty), name in game; "name:kind" lines (kind: owner, media, player)
globalThis.eoTag = (address, name) => withOwn(others(address, name), name);
const others = (address, name) => {
  const key = serverKey(address), now = Date.now();
  if (key !== S.key) { S.key = key; S.out = ''; S.at = 0; S.wait = 0; }
  if (!token() && !launcher) return S.out = '';
  if (!key) {
    // left the server: say so once, so the tag doesn't stay behind for others
    if (S.told && !S.busy) { S.told = false; post('', name).catch(() => {}); }
    return '';
  }
  if (S.busy || now - S.at < S.wait) return S.out;
  S.busy = true; S.at = now; S.wait = EVERY;
  publicName(key).then(server => post(server, name)).then(d => {
    S.busy = false; S.told = true;
    if (S.key !== key) return;
    S.out = !d?.ok ? '' : (d.here || []).filter(h => h && /^[a-z0-9_]{3,16}$/.test(h.mc))
      .map(h => `${h.mc}:${h.icon === 'owner' || h.icon === 'media' ? h.icon : 'player'}`).join('\n');
  }).catch(() => { S.busy = false; if (S.key === key) S.wait = RETRY; });
  return S.out;
};
})();

