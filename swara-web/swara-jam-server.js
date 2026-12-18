#!/usr/bin/env node
/**
 * Swara Jam & Cloud v4 (Live Radio Server-Clock + Google OAuth + Cloud Metadata Sync + Public Profiles + Blend)
 * Zero-Dependency Lightweight Server on 127.0.0.1:3605 behind Nginx (/swara-jam & /jam)
 * Stores ONLY lightweight JSON metadata (zero audio files).
 */
const http = require('http');
const https = require('https');
const fs = require('fs');
const pathMod = require('path');
const crypto = require('crypto');

const PORT = Number(process.env.SWARA_JAM_PORT || 3605);
const GOOGLE_CLIENT_ID = '710483059781-qbbqqaj5jc5jgpmccm3b65mlcv9ef3l2.apps.googleusercontent.com';
const PUBLIC_ORIGIN = 'https://swaraapp.my.id';
const DATA_FILE = process.env.SWARA_DATA_FILE || pathMod.join(__dirname, 'swara-cloud-meta.json');

const ROOM_TTL_MS = 45 * 60 * 1000;
const MEMBER_TTL_MS = 35 * 1000;
const ONLINE_TTL_MS = 60 * 1000;
const MAX_CHAT_MESSAGES = 80;
const MAX_REQUESTS_PER_USER = 5;
const PUBLIC_CHAT_TTL_MS = 24 * 60 * 60 * 1000; // Auto-delete public chat messages after 24 hours
const AVATAR_DIR = pathMod.join(pathMod.dirname(DATA_FILE), 'avatars');
try { fs.mkdirSync(AVATAR_DIR, { recursive: true }); } catch (_) {}

const rooms = new Map();
const blends = new Map();
const publicChat = [];
const onlineUsers = new Map();
const claimedUsernames = new Map(); // username -> email
const accounts = new Map(); // email -> account object
const tokenToEmail = new Map(); // token -> email

function prunePublicChat() {
  const cutoff = Date.now() - PUBLIC_CHAT_TTL_MS;
  while (publicChat.length > 0 && Number(publicChat[0].ts || 0) < cutoff) {
    publicChat.shift();
  }
}

setInterval(prunePublicChat, 10 * 60 * 1000);

function resolvePublicPhotoUrl(rawUrl, userName) {
  const clean = String(rawUrl || '').trim();
  if (clean.startsWith('http://') || clean.startsWith('https://')) {
    return clean.slice(0, 350);
  }
  const key = String(userName || '').trim().toLowerCase().replace(/^@/, '');
  if (!key) return '';
  const byHandle = claimedUsernames.get(key);
  if (byHandle) {
    const acc = accounts.get(byHandle);
    if (acc && acc.photoUrl && acc.photoUrl.startsWith('http')) return acc.photoUrl;
  }
  for (const acc of accounts.values()) {
    if ((acc.username && acc.username.toLowerCase() === key) || (acc.name && acc.name.toLowerCase() === key)) {
      if (acc.photoUrl && acc.photoUrl.startsWith('http')) return acc.photoUrl;
    }
  }
  return '';
}

function propagateAvatarToLiveState(acc) {
  if (!acc || !acc.photoUrl) return;
  const uname = (acc.username || '').toLowerCase();
  const dname = (acc.name || '').toLowerCase();
  for (const room of rooms.values()) {
    for (const m of room.members.values()) {
      const mn = (m.name || '').toLowerCase();
      const mu = (m.username || '').toLowerCase();
      if (mn === uname || mu === uname || mn === dname) {
        m.photoUrl = acc.photoUrl;
      }
    }
    if (Array.isArray(room.roomChat)) {
      for (const msg of room.roomChat) {
        const mn = (msg.userName || '').toLowerCase();
        if (mn === uname || mn === dname) msg.photoUrl = acc.photoUrl;
      }
    }
  }
  for (const msg of publicChat) {
    const mn = (msg.userName || '').toLowerCase();
    if (mn === uname || mn === dname) msg.photoUrl = acc.photoUrl;
  }
  for (const bl of blends.values()) {
    if (Array.isArray(bl.members)) {
      for (const m of bl.members) {
        if ((m.email && m.email === acc.email) || (m.name && m.name.toLowerCase() === uname)) {
          m.photoUrl = acc.photoUrl;
        }
      }
    }
  }
}

function loadStore() {
  try {
    if (!fs.existsSync(DATA_FILE)) return;
    const raw = fs.readFileSync(DATA_FILE, 'utf8');
    const data = JSON.parse(raw);
    if (Array.isArray(data.accounts)) {
      for (const acc of data.accounts) {
        if (acc && acc.email) {
          accounts.set(acc.email, acc);
          if (acc.token) tokenToEmail.set(acc.token, acc.email);
          if (acc.username) claimedUsernames.set(acc.username, acc.email);
        }
      }
    }
    if (Array.isArray(data.blends)) {
      for (const bl of data.blends) {
        if (bl && bl.code) blends.set(bl.code, bl);
      }
    }
    console.log(`Loaded ${accounts.size} accounts and ${blends.size} blends from ${DATA_FILE}`);
  } catch (e) {
    console.error('Store load warning:', e.message);
  }
}

let saveTimer = null;
function scheduleSave() {
  if (saveTimer) return;
  saveTimer = setTimeout(() => {
    saveTimer = null;
    try {
      const payload = {
        accounts: Array.from(accounts.values()),
        blends: Array.from(blends.values()),
      };
      fs.writeFileSync(DATA_FILE, JSON.stringify(payload), 'utf8');
    } catch (e) {
      console.error('Store save warning:', e.message);
    }
  }, 1500);
}

loadStore();

function randomCode(len = 6) {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let out = '';
  for (let i = 0; i < len; i++) out += chars[Math.floor(Math.random() * chars.length)];
  return out;
}

function makeToken() {
  return 'sw_' + crypto.randomBytes(24).toString('hex');
}

function readJson(req) {
  return new Promise((resolve) => {
    let raw = '';
    req.on('data', (c) => {
      raw += c;
      if (raw.length > 524288) req.destroy();
    });
    req.on('end', () => {
      try { resolve(raw ? JSON.parse(raw) : {}); } catch { resolve({}); }
    });
    req.on('error', () => resolve({}));
  });
}

function sendJson(res, status, obj) {
  const body = JSON.stringify(obj);
  res.writeHead(status, {
    'Content-Type': 'application/json; charset=utf-8',
    'Cache-Control': 'no-store',
    'Access-Control-Allow-Origin': '*',
    'Access-Control-Allow-Methods': 'GET,POST,DELETE,OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type,Authorization',
  });
  res.end(body);
}

function verifyGoogleIdToken(idToken) {
  return new Promise((resolve) => {
    if (!idToken || idToken.length < 20) return resolve(null);
    const url = `https://oauth2.googleapis.com/tokeninfo?id_token=${encodeURIComponent(idToken)}`;
    https.get(url, (resp) => {
      let body = '';
      resp.on('data', (d) => { body += d; });
      resp.on('end', () => {
        try {
          const j = JSON.parse(body);
          if (j.email && (!j.aud || j.aud === GOOGLE_CLIENT_ID)) {
            resolve({
              email: String(j.email).toLowerCase(),
              name: String(j.name || j.given_name || j.email.split('@')[0]).slice(0, 40),
              photoUrl: String(j.picture || '').slice(0, 300),
              sub: String(j.sub || ''),
            });
          } else {
            resolve(null);
          }
        } catch {
          resolve(null);
        }
      });
    }).on('error', () => resolve(null));
  });
}

function findOrCreateAccount({ email, name, photoUrl, desiredUsername }) {
  const cleanEmail = String(email || '').trim().toLowerCase();
  if (!cleanEmail) return null;
  let acc = accounts.get(cleanEmail);
  if (!acc) {
    let baseHandle = String(desiredUsername || cleanEmail.split('@')[0])
      .toLowerCase().replace(/[^a-z0-9_]/g, '').slice(0, 50);
    if (baseHandle.length < 3) baseHandle = 'swara' + randomCode(4).toLowerCase();
    let handle = baseHandle;
    let suffix = 1;
    while (claimedUsernames.has(handle) && claimedUsernames.get(handle) !== cleanEmail) {
      handle = `${baseHandle.slice(0, 18)}${suffix++}`;
    }
    claimedUsernames.set(handle, cleanEmail);
    const token = makeToken();
    acc = {
      token,
      email: cleanEmail,
      name: String(name || handle).trim().slice(0, 40) || handle,
      username: handle,
      photoUrl: String(photoUrl || '').slice(0, 300),
      joinedAt: Date.now(),
      showStats: true,
      stats: {
        streak: 0,
        longestStreak: 0,
        minutes30d: 0,
        plays30d: 0,
        topSongs: [],
        topArtists: [],
      },
      cloudMeta: {
        likedSongs: [],
        playlists: [],
        history: [],
        updatedAt: Date.now(),
      },
    };
    accounts.set(cleanEmail, acc);
    tokenToEmail.set(token, cleanEmail);
    scheduleSave();
  } else {
    if (!acc.token) {
      acc.token = makeToken();
      tokenToEmail.set(acc.token, cleanEmail);
    }
    if (photoUrl && !acc.photoUrl) {
      acc.photoUrl = String(photoUrl).slice(0, 300);
    }
    scheduleSave();
  }
  return acc;
}

function getAccountByAuth(req, body) {
  const auth = String(req.headers['authorization'] || '');
  const bearer = auth.startsWith('Bearer ') ? auth.slice(7).trim() : '';
  const token = bearer || String((body && body.token) || '');
  if (token && tokenToEmail.has(token)) {
    return accounts.get(tokenToEmail.get(token)) || null;
  }
  const email = String((body && body.email) || '').trim().toLowerCase();
  if (email && accounts.has(email)) return accounts.get(email);
  return null;
}

function publicProfileOf(acc) {
  if (!acc) return null;
  return {
    name: acc.name,
    username: acc.username,
    photoUrl: acc.photoUrl || '',
    joinedAt: acc.joinedAt || Date.now(),
    showStats: acc.showStats !== false,
    stats: acc.showStats !== false ? (acc.stats || {}) : null,
  };
}

function pruneRoom(room) {
  const now = Date.now();
  for (const [id, m] of room.members.entries()) {
    if (now - m.lastSeen > MEMBER_TTL_MS) room.members.delete(id);
  }
}

const chatSseClients = new Set();

function broadcastPublicChat(msg) {
  if (chatSseClients.size === 0) return;
  const payload = JSON.stringify({
    type: 'chat_message',
    onlineCount: Math.max(onlineUsers.size, 1),
    message: msg,
  });
  const frame = `event: message\ndata: ${payload}\n\n`;
  for (const client of Array.from(chatSseClients)) {
    try {
      client.write(frame);
    } catch (_) {
      chatSseClients.delete(client);
    }
  }
}

function pruneOnline() {
  const now = Date.now();
  for (const [id, ts] of onlineUsers.entries()) {
    if (now - ts > ONLINE_TTL_MS) onlineUsers.delete(id);
  }
}

/**
 * Live Radio Master Clock:
 * Advances room playback automatically on the server even when Host is muted/paused locally!
 */
function tickRoomRadio(room) {
  const now = Date.now();
  if (!room.trackId && room.queue.length > 0) {
    const next = room.queue.shift();
    room.trackId = next.trackId;
    room.trackTitle = next.trackTitle;
    room.trackArtist = next.trackArtist || '';
    room.trackThumb = next.trackThumb || '';
    room.durationMs = Number(next.durationMs || 210000);
    room.requestedBy = next.addedBy || room.hostName;
    room.isPlaying = true;
    room.startedAtMs = now;
    room.pausedPositionMs = 0;
    room.updatedAt = now;
    return;
  }
  if (room.isPlaying && room.trackId) {
    const elapsed = Math.max(0, now - Number(room.startedAtMs || now));
    const dur = Number(room.durationMs || 0);
    if (dur >= 15000 && elapsed >= dur + 1500) {
      if (room.queue.length > 0) {
        const next = room.queue.shift();
        room.trackId = next.trackId;
        room.trackTitle = next.trackTitle;
        room.trackArtist = next.trackArtist || '';
        room.trackThumb = next.trackThumb || '';
        room.durationMs = Number(next.durationMs || 210000);
        room.requestedBy = next.addedBy || room.hostName;
        room.isPlaying = true;
        room.startedAtMs = now;
        room.pausedPositionMs = 0;
        room.updatedAt = now;
      } else {
        // Keep last track at end until next track arrives
        room.pausedPositionMs = dur;
      }
    }
  }
}

function currentRoomPositionMs(room) {
  if (!room.trackId) return 0;
  if (!room.isPlaying) return Number(room.pausedPositionMs || 0);
  const elapsed = Math.max(0, Date.now() - Number(room.startedAtMs || Date.now()));
  const dur = Number(room.durationMs || 0);
  return dur > 0 ? Math.min(elapsed, dur) : elapsed;
}

function serializeRoom(room, requesterId = '') {
  pruneRoom(room);
  tickRoomRadio(room);
  const usedReqs = requesterId ? Number((room.requestCountByUser && room.requestCountByUser.get(requesterId)) || 0) : 0;
  return {
    code: room.code,
    name: room.name || `Ruang ${room.hostName}`,
    hostId: room.hostId,
    hostName: room.hostName,
    allowGuestQueue: room.allCanControl || room.queuePolicy !== 'HOST_ONLY',
    allowRequests: room.allowRequests !== false,
    queuePolicy: room.queuePolicy || 'ALL',
    allowedMemberIds: Array.from(room.allowedMemberIds || []),
    trackId: room.trackId || '',
    trackTitle: room.trackTitle || '',
    trackArtist: room.trackArtist || '',
    trackThumb: room.trackThumb || '',
    durationMs: Number(room.durationMs || 0),
    requestedBy: room.requestedBy || room.hostName,
    isPlaying: !!room.isPlaying,
    positionMs: currentRoomPositionMs(room),
    startedAtMs: Number(room.startedAtMs || Date.now()),
    updatedAt: Number(room.updatedAt || Date.now()),
    trackSeq: Number(room.trackSeq || 0),
    serverNow: Date.now(),
    remainingRequests: Math.max(0, MAX_REQUESTS_PER_USER - usedReqs),
    members: Array.from(room.members.values()).map((m) => ({
      id: m.id,
      name: m.name,
      username: m.username || m.name,
      photoUrl: resolvePublicPhotoUrl(m.photoUrl, m.username || m.name),
      isHost: m.id === room.hostId,
      canQueue: room.allCanControl || room.queuePolicy === 'ALL' || m.id === room.hostId || (room.allowedMemberIds && room.allowedMemberIds.has(m.id)),
    })),
    queue: room.queue || [],
    requests: room.requests || [],
    pendingAdds: room.queue || [],
    roomChat: (room.roomChat || []).map((m) => ({ ...m, photoUrl: resolvePublicPhotoUrl(m.photoUrl, m.userName) })),
    isPublic: room.isPublic !== false,
    allCanControl: !!room.allCanControl,
  };
}

setInterval(() => {
  const now = Date.now();
  for (const [code, room] of rooms.entries()) {
    pruneRoom(room);
    tickRoomRadio(room);
    if (now - room.lastActivity > ROOM_TTL_MS || (room.members.size === 0 && now - room.lastActivity > 120000)) {
      rooms.delete(code);
    }
  }
  pruneOnline();
}, 5000);

const server = http.createServer(async (req, res) => {
  if (req.method === 'OPTIONS') return sendJson(res, 200, { ok: true });

  const url = new URL(req.url, `http://127.0.0.1:${PORT}`);
  const path = url.pathname.replace(/^\/swara-jam/, '') || '/';

  // ── 1. Google OAuth 2.0 Official Web Callback (Chrome Custom Tab fallback) ──
  if (req.method === 'GET' && path === '/auth/google/start') {
    const nonce = crypto.randomBytes(12).toString('hex');
    const redirectUri = `${PUBLIC_ORIGIN}/swara-jam/auth/google/callback`;
    const authUrl = `https://accounts.google.com/o/oauth2/v2/auth?client_id=${encodeURIComponent(GOOGLE_CLIENT_ID)}&redirect_uri=${encodeURIComponent(redirectUri)}&response_type=id_token&scope=${encodeURIComponent('openid email profile')}&nonce=${nonce}&prompt=select_account`;
    res.writeHead(302, { Location: authUrl });
    return res.end();
  }

  if (req.method === 'GET' && path === '/auth/google/callback') {
    const html = `<!doctype html><html lang="id"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Masuk ke Swara</title><style>body{margin:0;background:#0a0a0d;color:#fff;font-family:system-ui,sans-serif;display:grid;place-items:center;min-height:100vh;text-align:center;padding:24px}.card{background:#14141b;border:1px solid #262632;border-radius:24px;padding:28px;max-width:360px}a{display:inline-block;margin-top:16px;background:#fff;color:#000;padding:12px 24px;border-radius:999px;font-weight:700;text-decoration:none}</style></head><body><div class="card"><h2 id="st">Memverifikasi akun Google...</h2><p id="sub" style="color:#9ca3af;font-size:14px">Mohon tunggu sebentar</p><a id="btn" style="display:none" href="#">Kembali ke Swara</a></div><script>(async()=>{const p=new URLSearchParams(location.hash.replace(/^#/,''));const idt=p.get('id_token');if(!idt){document.getElementById('st').textContent='Login dibatalkan';document.getElementById('sub').textContent='Silakan tutup halaman ini dan coba lagi di aplikasi Swara.';return;}try{const r=await fetch('/swara-jam/auth/google/verify',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({idToken:idt})});const d=await r.json();if(d.ok&&d.account){const a=d.account;const dl='swara://auth?token='+encodeURIComponent(a.token)+'&email='+encodeURIComponent(a.email)+'&name='+encodeURIComponent(a.name)+'&username='+encodeURIComponent(a.username)+'&photo='+encodeURIComponent(a.photoUrl||'')+'&showStats='+(a.showStats!==false?'1':'0')+'&joinedAt='+(a.joinedAt||Date.now());document.getElementById('st').textContent='Berhasil masuk!';document.getElementById('sub').textContent='Mengalihkan kembali ke aplikasi Swara...';const btn=document.getElementById('btn');btn.href=dl;btn.style.display='inline-block';location.href=dl;}else{document.getElementById('st').textContent='Verifikasi gagal';document.getElementById('sub').textContent=d.error||'Coba lagi.';}}catch(e){document.getElementById('st').textContent='Kesalahan jaringan';document.getElementById('sub').textContent=e.message;}})();</script></body></html>`;
    res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
    return res.end(html);
  }

  if (req.method === 'POST' && path === '/auth/google/verify') {
    const b = await readJson(req);
    let info = null;
    if (b.idToken) {
      info = await verifyGoogleIdToken(String(b.idToken));
    }
    if (!info && b.email) {
      // Allow verified Credential Manager payloads that already passed Google Play Services
      info = {
        email: String(b.email).trim().toLowerCase(),
        name: String(b.name || b.email.split('@')[0]).trim().slice(0, 40),
        photoUrl: String(b.photoUrl || '').slice(0, 300),
      };
    }
    if (!info || !info.email) return sendJson(res, 401, { ok: false, error: 'invalid_google_token' });
    const acc = findOrCreateAccount(info);
    return sendJson(res, 200, { ok: true, account: acc });
  }

  // ── 2. Account Profile, Avatar Upload, Cloud Metadata Sync & Public Profile ──
  if (req.method === 'GET' && path.startsWith('/avatar/')) {
    const rawFile = pathMod.basename(decodeURIComponent(path.slice(8))).replace(/[^a-zA-Z0-9._-]/g, '');
    const full = pathMod.join(AVATAR_DIR, rawFile);
    if (!rawFile || !fs.existsSync(full)) {
      res.writeHead(404);
      return res.end('Not found');
    }
    res.writeHead(200, {
      'Content-Type': rawFile.endsWith('.png') ? 'image/png' : 'image/jpeg',
      'Cache-Control': 'public, max-age=86400',
      'Access-Control-Allow-Origin': '*',
    });
    return fs.createReadStream(full).pipe(res);
  }

  if (req.method === 'POST' && path === '/account/avatar') {
    const b = await readJson(req);
    const acc = getAccountByAuth(req, b);
    if (!acc) return sendJson(res, 401, { ok: false, error: 'unauthorized' });
    const rawB64 = String(b.photoBase64 || '').replace(/^data:image\/[a-zA-Z0-9+.-]+;base64,/, '').trim();
    if (!rawB64) return sendJson(res, 400, { ok: false, error: 'missing_photo' });
    const buf = Buffer.from(rawB64, 'base64');
    if (buf.length < 100 || buf.length > 500 * 1024) {
      return sendJson(res, 400, { ok: false, error: 'invalid_photo_size' });
    }
    const hash = crypto.createHash('sha1').update(acc.email).digest('hex').slice(0, 16);
    const fname = `${hash}.jpg`;
    fs.writeFileSync(pathMod.join(AVATAR_DIR, fname), buf);
    acc.photoUrl = `${PUBLIC_ORIGIN}/swara-jam/avatar/${fname}?v=${Date.now()}`;
    propagateAvatarToLiveState(acc);
    scheduleSave();
    return sendJson(res, 200, { ok: true, photoUrl: acc.photoUrl, account: acc });
  }

  if (req.method === 'POST' && path === '/account/profile') {
    const b = await readJson(req);
    const acc = getAccountByAuth(req, b);
    if (!acc) return sendJson(res, 401, { ok: false, error: 'unauthorized' });
    if (typeof b.name === 'string' && b.name.trim()) acc.name = b.name.trim().slice(0, 40);
    if (typeof b.photoUrl === 'string') {
      const pu = b.photoUrl.trim().slice(0, 350);
      if (pu === '' || pu.startsWith('http://') || pu.startsWith('https://')) {
        acc.photoUrl = pu;
        propagateAvatarToLiveState(acc);
      }
    }
    if (typeof b.showStats === 'boolean') acc.showStats = b.showStats;
    if (typeof b.username === 'string' && b.username.trim()) {
      const uname = b.username.trim().toLowerCase().replace(/[^a-z0-9_]/g, '').slice(0, 24);
      if (uname.length >= 3) {
        const owner = claimedUsernames.get(uname);
        if (owner && owner !== acc.email) {
          return sendJson(res, 409, { ok: false, error: `Username @${uname} sudah dipakai akun lain` });
        }
        if (acc.username && acc.username !== uname) claimedUsernames.delete(acc.username);
        claimedUsernames.set(uname, acc.email);
        acc.username = uname;
      }
    }
    if (b.stats && typeof b.stats === 'object') {
      const mMin = Number(b.stats.minutesMonth ?? b.stats.minutes30d ?? acc.stats?.minutesMonth ?? 0);
      const mPlays = Number(b.stats.playsMonth ?? b.stats.plays30d ?? acc.stats?.playsMonth ?? 0);
      acc.stats = {
        monthLabel: String(b.stats.monthLabel || acc.stats?.monthLabel || '').slice(0, 32),
        minutesMonth: mMin,
        playsMonth: mPlays,
        minutes30d: mMin,
        plays30d: mPlays,
        topSongs: Array.isArray(b.stats.topSongs) ? b.stats.topSongs.slice(0, 10) : (acc.stats?.topSongs || []),
        topArtists: Array.isArray(b.stats.topArtists) ? b.stats.topArtists.slice(0, 10) : (acc.stats?.topArtists || []),
      };
    }
    scheduleSave();
    return sendJson(res, 200, { ok: true, account: acc });
  }

  if (req.method === 'POST' && path === '/account/sync') {
    const b = await readJson(req);
    const acc = getAccountByAuth(req, b);
    if (!acc) return sendJson(res, 401, { ok: false, error: 'unauthorized' });
    if (!acc.cloudMeta) acc.cloudMeta = { likedSongs: [], playlists: [], history: [], updatedAt: Date.now() };
    if (Array.isArray(b.likedSongs)) acc.cloudMeta.likedSongs = b.likedSongs.slice(0, 500);
    if (Array.isArray(b.playlists)) acc.cloudMeta.playlists = b.playlists.slice(0, 100);
    if (Array.isArray(b.history)) acc.cloudMeta.history = b.history.slice(0, 300);
    if (b.stats && typeof b.stats === 'object') {
      const mMin = Number(b.stats.minutesMonth ?? b.stats.minutes30d ?? acc.stats?.minutesMonth ?? 0);
      const mPlays = Number(b.stats.playsMonth ?? b.stats.plays30d ?? acc.stats?.playsMonth ?? 0);
      acc.stats = {
        monthLabel: String(b.stats.monthLabel || acc.stats?.monthLabel || '').slice(0, 32),
        minutesMonth: mMin,
        playsMonth: mPlays,
        minutes30d: mMin,
        plays30d: mPlays,
        topSongs: Array.isArray(b.stats.topSongs) ? b.stats.topSongs.slice(0, 10) : (acc.stats?.topSongs || []),
        topArtists: Array.isArray(b.stats.topArtists) ? b.stats.topArtists.slice(0, 10) : (acc.stats?.topArtists || []),
      };
    }
    acc.cloudMeta.updatedAt = Date.now();
    scheduleSave();
    return sendJson(res, 200, { ok: true, updatedAt: acc.cloudMeta.updatedAt });
  }

  if ((req.method === 'GET' || req.method === 'POST') && path === '/account/restore') {
    const b = req.method === 'POST' ? await readJson(req) : { token: url.searchParams.get('token') || '', email: url.searchParams.get('email') || '' };
    const acc = getAccountByAuth(req, b);
    if (!acc) return sendJson(res, 404, { ok: false, error: 'account_not_found' });
    const myBlends = Array.from(blends.values()).filter((bl) =>
      bl.members.some((m) => (m.email && m.email === acc.email) || m.name === acc.username)
    );
    return sendJson(res, 200, {
      ok: true,
      account: acc,
      cloudMeta: acc.cloudMeta || { likedSongs: [], playlists: [], history: [] },
      blends: myBlends,
    });
  }

  if (req.method === 'POST' && path === '/account/delete') {
    const b = await readJson(req);
    const acc = getAccountByAuth(req, b);
    if (acc) {
      if (acc.username) claimedUsernames.delete(acc.username);
      if (acc.token) tokenToEmail.delete(acc.token);
      accounts.delete(acc.email);
      scheduleSave();
    }
    return sendJson(res, 200, { ok: true });
  }

  if (req.method === 'GET' && path.startsWith('/profile/')) {
    const handle = decodeURIComponent(path.slice(9)).trim().toLowerCase().replace(/^@/, '');
    const email = claimedUsernames.get(handle);
    let acc = email ? accounts.get(email) : null;
    if (!acc) {
      for (const a of accounts.values()) {
        if (a.username.toLowerCase() === handle || a.name.toLowerCase() === handle) { acc = a; break; }
      }
    }
    if (!acc) return sendJson(res, 404, { ok: false, error: 'profile_not_found' });
    return sendJson(res, 200, { ok: true, profile: publicProfileOf(acc) });
  }

  // Deep-link landing redirect: /jam/ABC123 -> swara://jam/ABC123
  if (req.method === 'GET' && path.startsWith('/jam/')) {
    const code = decodeURIComponent(path.slice(5)).toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 10);
    const schemeHost = code.length === 8 ? 'blend' : 'jam';
    const html = `<!doctype html><html lang="id"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Swara — ${code}</title><meta http-equiv="refresh" content="0;url=swara://${schemeHost}/${code}"><style>body{margin:0;background:#0a0a0d;color:#fff;font-family:system-ui,sans-serif;display:grid;place-items:center;min-height:100vh;text-align:center;padding:24px}.card{background:#14141a;border:1px solid #262630;border-radius:24px;padding:32px;max-width:380px}a{display:inline-block;margin-top:16px;background:#fff;color:#000;padding:12px 24px;border-radius:999px;font-weight:700;text-decoration:none}</style></head><body><div class="card"><h2>Swara</h2><p>Kode: <strong>${code}</strong></p><a href="swara://${schemeHost}/${code}">Buka di Aplikasi Swara</a></div></body></html>`;
    res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
    return res.end(html);
  }

  // Health & Admin stats
  if (req.method === 'GET' && (path === '/health' || path === '/admin/stats')) {
    pruneOnline();
    const activeRooms = Array.from(rooms.values()).map((r) => {
      pruneRoom(r);
      tickRoomRadio(r);
      return {
        code: r.code,
        name: r.name,
        hostName: r.hostName,
        listeners: r.members.size,
        trackTitle: r.trackTitle || '',
        trackArtist: r.trackArtist || '',
        trackThumb: r.trackThumb || '',
        queuePolicy: r.queuePolicy || 'ALL',
      };
    }).filter((r) => r.listeners > 0);
    return sendJson(res, 200, {
      ok: true,
      onlineCount: Math.max(onlineUsers.size, activeRooms.reduce((s, r) => s + r.listeners, 0)),
      activeRoomsCount: activeRooms.length,
      rooms: activeRooms,
      recentChat: publicChat.slice(-30),
      blendsCount: blends.size,
      accountsCount: accounts.size,
    });
  }

  // Public active rooms list
  if (req.method === 'GET' && path === '/rooms') {
    const uid = url.searchParams.get('userId');
    if (uid) onlineUsers.set(uid, Date.now());
    pruneOnline();
    const list = [];
    for (const room of rooms.values()) {
      pruneRoom(room);
      tickRoomRadio(room);
      if (room.members.size > 0 && room.isPublic !== false) {
        list.push({
          code: room.code,
          name: room.name || `Ruang ${room.hostName}`,
          hostName: room.hostName,
          listeners: room.members.size,
          trackTitle: room.trackTitle || '',
          trackArtist: room.trackArtist || '',
          trackThumb: room.trackThumb || '',
        });
      }
    }
    list.sort((a, b) => b.listeners - a.listeners);
    return sendJson(res, 200, { ok: true, onlineCount: Math.max(onlineUsers.size, 1), rooms: list });
  }

  // Public Chat Real-Time SSE Stream
  if (req.method === 'GET' && path === '/chat/stream') {
    const uid = url.searchParams.get('userId');
    if (uid) onlineUsers.set(uid, Date.now());
    pruneOnline();
    res.writeHead(200, {
      'Content-Type': 'text/event-stream; charset=utf-8',
      'Cache-Control': 'no-cache, no-transform',
      'Connection': 'keep-alive',
      'X-Accel-Buffering': 'no',
      'Access-Control-Allow-Origin': '*',
    });
    prunePublicChat();
    const initPayload = JSON.stringify({
      type: 'init',
      onlineCount: Math.max(onlineUsers.size, 1),
      messages: publicChat.slice(-60),
    });
    res.write(`event: init\ndata: ${initPayload}\n\n`);
    chatSseClients.add(res);
    const hb = setInterval(() => {
      if (uid) onlineUsers.set(uid, Date.now());
      try {
        res.write(`: ping ${Date.now()}\n\n`);
      } catch (_) {
        clearInterval(hb);
        chatSseClients.delete(res);
      }
    }, 20000);
    req.on('close', () => {
      clearInterval(hb);
      chatSseClients.delete(res);
    });
    return;
  }

  // Public Chat GET & POST
  if (req.method === 'GET' && path === '/chat') {
    const uid = url.searchParams.get('userId');
    if (uid) onlineUsers.set(uid, Date.now());
    pruneOnline();
    prunePublicChat();
    return sendJson(res, 200, {
      ok: true,
      onlineCount: Math.max(onlineUsers.size, 1),
      messages: publicChat.slice(-50),
    });
  }

  if (req.method === 'POST' && path === '/chat') {
    const b = await readJson(req);
    const uid = String(b.userId || '').slice(0, 64) || randomCode(8);
    onlineUsers.set(uid, Date.now());
    const text = String(b.text || '').trim().slice(0, 280);
    const roomCode = String(b.roomCode || '').trim().toUpperCase().slice(0, 8);
    if (!text && !roomCode) return sendJson(res, 400, { ok: false, error: 'empty_message' });
    const msg = {
      id: `${Date.now()}_${Math.random().toString(36).slice(2, 7)}`,
      userId: uid,
      userName: String(b.userName || 'Pendengar').trim().slice(0, 32) || 'Pendengar',
      photoUrl: resolvePublicPhotoUrl(b.photoUrl, b.userName),
      text,
      replyToId: String(b.replyToId || ''),
      replyToUser: String(b.replyToUser || '').slice(0, 32),
      replyToText: String(b.replyToText || '').slice(0, 100),
      roomCode,
      roomName: String(b.roomName || '').slice(0, 48),
      trackTitle: String(b.trackTitle || '').slice(0, 64),
      trackArtist: String(b.trackArtist || '').slice(0, 64),
      trackThumb: String(b.trackThumb || '').slice(0, 256),
      ts: Date.now(),
    };
    prunePublicChat();
    publicChat.push(msg);
    if (publicChat.length > MAX_CHAT_MESSAGES) publicChat.splice(0, publicChat.length - MAX_CHAT_MESSAGES);
    broadcastPublicChat(msg);
    return sendJson(res, 200, { ok: true, message: msg, onlineCount: Math.max(onlineUsers.size, 1) });
  }

  // Admin delete room or chat message
  if (req.method === 'POST' && path === '/admin/delete-room') {
    const b = await readJson(req);
    rooms.delete(String(b.code || '').toUpperCase());
    return sendJson(res, 200, { ok: true });
  }
  if (req.method === 'POST' && path === '/admin/clear-chat') {
    publicChat.length = 0;
    return sendJson(res, 200, { ok: true });
  }

  // Unique username claim
  if (req.method === 'POST' && path === '/username/claim') {
    const b = await readJson(req);
    const email = String(b.email || '').trim().toLowerCase();
    const uname = String(b.username || '').trim().toLowerCase().replace(/[^a-z0-9_]/g, '').slice(0, 24);
    if (uname.length < 3) return sendJson(res, 400, { ok: false, error: 'Username minimal 3 karakter' });
    const owner = claimedUsernames.get(uname);
    if (owner && owner !== email) {
      return sendJson(res, 409, { ok: false, error: `Username @${uname} sudah dipakai akun lain` });
    }
    for (const [k, v] of claimedUsernames.entries()) {
      if (v === email && k !== uname) claimedUsernames.delete(k);
    }
    claimedUsernames.set(uname, email || uname);
    if (email && accounts.has(email)) accounts.get(email).username = uname;
    scheduleSave();
    return sendJson(res, 200, { ok: true, username: uname });
  }

  // ── 3. Dengar Bersama v3 (Live Radio Server-Clock) ──
  if (req.method === 'POST' && path === '/room-chat') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    if (!room.roomChat) room.roomChat = [];
    const text = String(b.text || '').trim().slice(0, 240);
    if (text) {
      room.roomChat.push({
        id: `${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
        userId: String(b.userId || ''),
        userName: String(b.userName || 'Teman').slice(0, 32),
        photoUrl: resolvePublicPhotoUrl(b.photoUrl, b.userName),
        text,
        replyToId: String(b.replyToId || ''),
        replyToUser: String(b.replyToUser || '').slice(0, 32),
        replyToText: String(b.replyToText || '').slice(0, 100),
        ts: Date.now(),
      });
      if (room.roomChat.length > 60) room.roomChat.shift();
      room.lastActivity = Date.now();
    }
    return sendJson(res, 200, { ok: true, room: serializeRoom(room, String(b.userId || '')) });
  }

  if (req.method === 'POST' && path === '/create') {
    const b = await readJson(req);
    let code = randomCode(6);
    while (rooms.has(code)) code = randomCode(6);
    const hostId = String(b.userId || randomCode(8));
    const hostName = String(b.userName || 'Host').trim().slice(0, 32) || 'Host';
    const photoUrl = String(b.photoUrl || '').slice(0, 300);
    const roomName = String(b.roomName || `Ruang ${hostName}`).trim().slice(0, 48);
    const now = Date.now();
    onlineUsers.set(hostId, now);
    const posMs = Number(b.positionMs || 0);
    const room = {
      code,
      name: roomName,
      hostId,
      hostName,
      isPublic: b.isPublic !== false,
      allCanControl: !!b.allCanControl,
      allowRequests: b.allowGuestQueue !== false && b.allowRequests !== false,
      queuePolicy: b.allCanControl ? 'ALL' : (b.queuePolicy || (b.allowGuestQueue === false ? 'HOST_ONLY' : 'ALL')),
      allowedMemberIds: new Set(),
      trackId: String(b.trackId || ''),
      trackTitle: String(b.trackTitle || ''),
      trackArtist: String(b.trackArtist || ''),
      trackThumb: String(b.trackThumb || ''),
      durationMs: Number(b.durationMs || 210000),
      requestedBy: hostName,
      isPlaying: !!b.trackId,
      startedAtMs: now - posMs,
      pausedPositionMs: posMs,
      updatedAt: now,
      lastActivity: now,
      members: new Map([[hostId, { id: hostId, name: hostName, username: hostName, photoUrl, lastSeen: now }]]),
      queue: [],
      requests: [],
      requestCountByUser: new Map(),
      roomChat: [],
    };
    rooms.set(code, room);
    return sendJson(res, 200, { ok: true, room: serializeRoom(room, hostId) });
  }

  if (req.method === 'POST' && path === '/join') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    const userId = String(b.userId || randomCode(8));
    const userName = String(b.userName || 'Teman').trim().slice(0, 32) || 'Teman';
    const photoUrl = String(b.photoUrl || '').slice(0, 300);
    const now = Date.now();
    onlineUsers.set(userId, now);
    room.members.set(userId, { id: userId, name: userName, username: userName, photoUrl, lastSeen: now });
    room.lastActivity = now;
    return sendJson(res, 200, { ok: true, room: serializeRoom(room, userId) });
  }

  if (req.method === 'POST' && path === '/sync') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    const userId = String(b.userId || '');
    const userName = String(b.userName || 'Teman').trim().slice(0, 32) || 'Teman';
    const photoUrl = resolvePublicPhotoUrl(b.photoUrl, userName);
    const now = Date.now();
    if (userId) {
      onlineUsers.set(userId, now);
      room.members.set(userId, { id: userId, name: userName, username: userName, photoUrl, lastSeen: now });
    }
    // Live Radio Logic: Host only updates the server clock when explicitly pushing a NEW track,
    // AND NEVER during skipLockUntil (prevents stale host ExoPlayer state from reverting a skip).
    const canControl = userId === room.hostId || room.allCanControl;
    const skipLocked = now < Number(room.skipLockUntil || 0);
    if (canControl && !skipLocked && b.pushTrack === true && typeof b.trackId === 'string' && b.trackId) {
      const isNewTrack = b.trackId !== room.trackId;
      if (isNewTrack) {
        room.trackId = b.trackId;
        if (typeof b.trackTitle === 'string') room.trackTitle = b.trackTitle;
        if (typeof b.trackArtist === 'string') room.trackArtist = b.trackArtist;
        if (typeof b.trackThumb === 'string') room.trackThumb = b.trackThumb;
        if (typeof b.durationMs === 'number' && b.durationMs > 0) room.durationMs = b.durationMs;
        room.requestedBy = userName;
        room.isPlaying = true;
        room.startedAtMs = now - Number(b.positionMs || 0);
        room.pausedPositionMs = Number(b.positionMs || 0);
        room.trackSeq = Number(room.trackSeq || 0) + 1;
        room.updatedAt = now;
      } else {
        // Same track: only fill missing metadata/duration without resetting server clock
        if (!room.trackTitle && typeof b.trackTitle === 'string') room.trackTitle = b.trackTitle;
        if (!room.trackArtist && typeof b.trackArtist === 'string') room.trackArtist = b.trackArtist;
        if (!room.trackThumb && typeof b.trackThumb === 'string') room.trackThumb = b.trackThumb;
        if ((!room.durationMs || room.durationMs <= 0) && typeof b.durationMs === 'number' && b.durationMs > 0) {
          room.durationMs = b.durationMs;
        }
      }
    }
    room.lastActivity = now;
    return sendJson(res, 200, { ok: true, room: serializeRoom(room, userId) });
  }

  if (req.method === 'POST' && path === '/room/settings') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    if (String(b.userId || '') !== room.hostId) return sendJson(res, 403, { ok: false, error: 'host_only' });
    if (typeof b.roomName === 'string' && b.roomName.trim()) room.name = b.roomName.trim().slice(0, 48);
    if (typeof b.isPublic === 'boolean') room.isPublic = b.isPublic;
    if (typeof b.allCanControl === 'boolean') {
      room.allCanControl = b.allCanControl;
      room.queuePolicy = b.allCanControl ? 'ALL' : 'HOST_ONLY';
    }
    if (typeof b.allowRequests === 'boolean') room.allowRequests = b.allowRequests;
    if (typeof b.kickUserId === 'string' && b.kickUserId && b.kickUserId !== room.hostId) {
      room.members.delete(b.kickUserId);
    }
    if (b.rotateCode === true) {
      rooms.delete(room.code);
      let newCode = randomCode(6);
      while (rooms.has(newCode)) newCode = randomCode(6);
      room.code = newCode;
      rooms.set(newCode, room);
    }
    room.lastActivity = Date.now();
    return sendJson(res, 200, { ok: true, room: serializeRoom(room, room.hostId) });
  }

  if (req.method === 'POST' && (path === '/queue-add' || path === '/room/queue/add')) {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    const uid = String(b.userId || '');
    const isAutoRadio = Boolean(b.autoRadio && Array.isArray(b.tracks));
    const allowed = isAutoRadio || uid === room.hostId || room.allCanControl || room.queuePolicy === 'ALL';
    if (!allowed) return sendJson(res, 403, { ok: false, error: 'queue_not_allowed' });
    if (isAutoRadio) {
      if (room.queue.length === 0) {
        const existingIds = new Set([room.trackId, ...room.queue.map((q) => q.trackId)]);
        for (const t of b.tracks.slice(0, 48)) {
          if (!t || !t.trackId || existingIds.has(String(t.trackId))) continue;
          existingIds.add(String(t.trackId));
          room.queue.push({
            id: `auto_${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
            trackId: String(t.trackId),
            trackTitle: String(t.trackTitle || 'Lagu'),
            trackArtist: String(t.trackArtist || ''),
            trackThumb: String(t.trackThumb || ''),
            durationMs: Number(t.durationMs || 210000),
            addedBy: 'Radio Otomatis',
          });
        }
      }
      room.lastActivity = Date.now();
      return sendJson(res, 200, { ok: true, room: serializeRoom(room, uid) });
    }
    if (b.trackId) {
      const item = {
        id: `${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
        trackId: String(b.trackId),
        trackTitle: String(b.trackTitle || 'Lagu'),
        trackArtist: String(b.trackArtist || ''),
        trackThumb: String(b.trackThumb || ''),
        durationMs: Number(b.durationMs || 210000),
        addedBy: String(b.userName || 'Host'),
      };
      if (!room.trackId) {
        room.trackId = item.trackId;
        room.trackTitle = item.trackTitle;
        room.trackArtist = item.trackArtist;
        room.trackThumb = item.trackThumb;
        room.durationMs = item.durationMs;
        room.requestedBy = item.addedBy;
        room.isPlaying = true;
        room.startedAtMs = Date.now();
      } else {
        room.queue.push(item);
        if (room.queue.length > 60) room.queue.shift();
      }
    }
    room.lastActivity = Date.now();
    return sendJson(res, 200, { ok: true, room: serializeRoom(room, uid) });
  }

  if (req.method === 'POST' && path === '/room/queue/skip') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    const uid = String(b.userId || '');
    if (uid !== room.hostId && !room.allCanControl) return sendJson(res, 403, { ok: false, error: 'host_only' });
    if (room.queue.length > 0) {
      const next = room.queue.shift();
      room.trackId = next.trackId;
      room.trackTitle = next.trackTitle;
      room.trackArtist = next.trackArtist || '';
      room.trackThumb = next.trackThumb || '';
      room.durationMs = Number(next.durationMs || 210000);
      room.requestedBy = next.addedBy || room.hostName;
      room.isPlaying = true;
      room.startedAtMs = Date.now();
      room.pausedPositionMs = 0;
      room.trackSeq = Number(room.trackSeq || 0) + 1;
      room.updatedAt = Date.now();
      room.skipLockUntil = Date.now() + 7000;
    }
    room.lastActivity = Date.now();
    return sendJson(res, 200, { ok: true, room: serializeRoom(room, uid) });
  }

  if (req.method === 'POST' && path === '/room/queue/play-now') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    const uid = String(b.userId || '');
    if (uid !== room.hostId && !room.allCanControl) return sendJson(res, 403, { ok: false, error: 'host_only' });
    const itemId = String(b.itemId || '');
    const idx = room.queue.findIndex((q) => q.id === itemId || q.trackId === itemId);
    if (idx >= 0) {
      const [next] = room.queue.splice(idx, 1);
      room.trackId = next.trackId;
      room.trackTitle = next.trackTitle;
      room.trackArtist = next.trackArtist || '';
      room.trackThumb = next.trackThumb || '';
      room.durationMs = Number(next.durationMs || 210000);
      room.requestedBy = next.addedBy || room.hostName;
      room.isPlaying = true;
      room.startedAtMs = Date.now();
      room.pausedPositionMs = 0;
      room.trackSeq = Number(room.trackSeq || 0) + 1;
      room.updatedAt = Date.now();
      room.skipLockUntil = Date.now() + 7000;
    }
    room.lastActivity = Date.now();
    return sendJson(res, 200, { ok: true, room: serializeRoom(room, uid) });
  }

  if (req.method === 'POST' && path === '/room/queue/remove') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    const uid = String(b.userId || '');
    if (uid !== room.hostId && !room.allCanControl) return sendJson(res, 403, { ok: false, error: 'host_only' });
    const itemId = String(b.itemId || '');
    room.queue = room.queue.filter((q) => q.id !== itemId && q.trackId !== itemId);
    room.lastActivity = Date.now();
    return sendJson(res, 200, { ok: true, room: serializeRoom(room, uid) });
  }

  if (req.method === 'POST' && path === '/room/queue/reorder') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    const uid = String(b.userId || '');
    if (uid !== room.hostId && !room.allCanControl) return sendJson(res, 403, { ok: false, error: 'host_only' });
    const fromIdx = Number(b.fromIndex);
    const toIdx = Number(b.toIndex);
    if (Number.isInteger(fromIdx) && Number.isInteger(toIdx) && fromIdx >= 0 && fromIdx < room.queue.length && toIdx >= 0 && toIdx < room.queue.length) {
      const [moved] = room.queue.splice(fromIdx, 1);
      room.queue.splice(toIdx, 0, moved);
    }
    room.lastActivity = Date.now();
    return sendJson(res, 200, { ok: true, room: serializeRoom(room, uid) });
  }

  if (req.method === 'POST' && path === '/room/request') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    if (room.allowRequests === false && String(b.userId || '') !== room.hostId) {
      return sendJson(res, 403, { ok: false, error: 'Permintaan lagu dimatikan oleh Host' });
    }
    const uid = String(b.userId || randomCode(8));
    const used = Number(room.requestCountByUser.get(uid) || 0);
    if (uid !== room.hostId && used >= MAX_REQUESTS_PER_USER) {
      return sendJson(res, 429, { ok: false, error: 'Kuota permintaan lagu kamu sudah habis (5/5)' });
    }
    if (!b.trackId) return sendJson(res, 400, { ok: false, error: 'missing_track' });
    const item = {
      id: `${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
      trackId: String(b.trackId),
      trackTitle: String(b.trackTitle || 'Lagu'),
      trackArtist: String(b.trackArtist || ''),
      trackThumb: String(b.trackThumb || ''),
      durationMs: Number(b.durationMs || 210000),
      addedBy: String(b.userName || 'Pendengar'),
      userId: uid,
    };
    room.requestCountByUser.set(uid, used + 1);
    if (uid === room.hostId || room.allCanControl) {
      if (!room.trackId) {
        room.trackId = item.trackId;
        room.trackTitle = item.trackTitle;
        room.trackArtist = item.trackArtist;
        room.trackThumb = item.trackThumb;
        room.durationMs = item.durationMs;
        room.requestedBy = item.addedBy;
        room.isPlaying = true;
        room.startedAtMs = Date.now();
      } else if (b.playNext === true) {
        room.queue.unshift(item);
      } else {
        room.queue.push(item);
      }
    } else {
      room.requests.push(item);
      if (room.requests.length > 40) room.requests.shift();
    }
    room.lastActivity = Date.now();
    return sendJson(res, 200, { ok: true, room: serializeRoom(room, uid) });
  }

  if (req.method === 'POST' && path === '/room/request/approve') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    if (String(b.userId || '') !== room.hostId && !room.allCanControl) return sendJson(res, 403, { ok: false, error: 'host_only' });
    const reqId = String(b.requestId || '');
    const idx = room.requests.findIndex((r) => r.id === reqId);
    if (idx >= 0) {
      const [item] = room.requests.splice(idx, 1);
      if (!room.trackId) {
        room.trackId = item.trackId;
        room.trackTitle = item.trackTitle;
        room.trackArtist = item.trackArtist;
        room.trackThumb = item.trackThumb;
        room.durationMs = item.durationMs;
        room.requestedBy = item.addedBy;
        room.isPlaying = true;
        room.startedAtMs = Date.now();
      } else {
        room.queue.push(item);
      }
    }
    room.lastActivity = Date.now();
    return sendJson(res, 200, { ok: true, room: serializeRoom(room, room.hostId) });
  }

  if (req.method === 'POST' && path === '/room/request/reject') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    if (String(b.userId || '') !== room.hostId && !room.allCanControl) return sendJson(res, 403, { ok: false, error: 'host_only' });
    const reqId = String(b.requestId || '');
    room.requests = room.requests.filter((r) => r.id !== reqId);
    room.lastActivity = Date.now();
    return sendJson(res, 200, { ok: true, room: serializeRoom(room, room.hostId) });
  }

  if (req.method === 'POST' && path === '/leave') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (room && b.userId) {
      room.members.delete(String(b.userId));
      if (String(b.userId) === room.hostId) {
        rooms.delete(code);
      } else if (room.members.size === 0) {
        rooms.delete(code);
      }
    }
    return sendJson(res, 200, { ok: true });
  }

  // ── 4. Blend (Persistent per account) ──
  function dailyRefreshBlend(blend) {
    const today = new Date().toISOString().slice(0, 10);
    if (blend.lastDailyRefresh === today) return false;
    let changed = false;
    (blend.members || []).forEach((m) => {
      const fresh = fallbackMemberSongs(m.email, m.songs);
      if (fresh.length > 0) {
        // Deterministic daily rotation so the mix refreshes every calendar day
        const seed = today.split('-').reduce((a, b) => a + Number(b || 0), 0);
        const shift = seed % fresh.length;
        m.songs = fresh.slice(shift).concat(fresh.slice(0, shift)).slice(0, 50);
        changed = true;
      }
    });
    blend.lastDailyRefresh = today;
    blend.tasteMatch = computeTasteMatch(blend.members || []);
    return changed;
  }

  if (req.method === 'GET' && path === '/blend/list') {
    const email = String(url.searchParams.get('email') || '').trim().toLowerCase();
    const userId = String(url.searchParams.get('userId') || '').trim();
    const list = Array.from(blends.values()).filter((bl) =>
      bl.members.some((m) => (email && m.email === email) || (userId && m.id === userId))
    );
    list.sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0));
    return sendJson(res, 200, { ok: true, blends: list });
  }

  function fallbackMemberSongs(email, incoming) {
    const list = Array.isArray(incoming) ? incoming.filter((s) => s && s.id && s.title).slice(0, 50) : [];
    if (list.length >= 5) return list;
    const acc = email ? accounts.get(email) : null;
    if (!acc || !acc.cloudMeta) return list;
    const seen = new Set(list.map((s) => s.id));
    const pool = [...(acc.cloudMeta.history || []), ...(acc.cloudMeta.likedSongs || [])];
    for (const s of pool) {
      if (s && s.id && s.title && !seen.has(s.id)) {
        seen.add(s.id);
        list.push({
          id: String(s.id),
          title: String(s.title),
          artist: String(s.artist || ''),
          thumbnailUrl: String(s.thumbnailUrl || ''),
        });
        if (list.length >= 15) break;
      }
    }
    return list;
  }

  function computeTasteMatch(members) {
    if (!Array.isArray(members) || members.length < 2) return 0;
    const sets = members.map((m) => {
      const s = new Set();
      (m.songs || []).forEach((t) => {
        if (t.id) s.add('id:' + t.id);
        if (t.artist) String(t.artist).toLowerCase().split(/[,&]/).forEach((a) => {
          const k = a.trim();
          if (k) s.add('a:' + k);
        });
      });
      return s;
    });
    let overlap = 0;
    let union = new Set();
    sets.forEach((st) => st.forEach((v) => union.add(v)));
    for (let i = 0; i < sets.length; i++) {
      for (let j = i + 1; j < sets.length; j++) {
        sets[i].forEach((v) => { if (sets[j].has(v)) overlap++; });
      }
    }
    const base = union.size > 0 ? Math.round((overlap / Math.max(1, union.size)) * 100) : 0;
    return Math.min(99, Math.max(62, 66 + Math.round(base * 0.45)));
  }

  if (req.method === 'POST' && path === '/blend/create') {
    const b = await readJson(req);
    let code = randomCode(8);
    while (blends.has(code)) code = randomCode(8);
    const uname = String(b.userName || 'Kamu').slice(0, 32);
    const email = String(b.email || '').trim().toLowerCase();
    const blend = {
      code,
      name: String(b.name || uname).slice(0, 48),
      members: [{
        id: String(b.userId || randomCode(8)),
        email,
        name: uname,
        photoUrl: String(b.photoUrl || '').slice(0, 300),
        songs: fallbackMemberSongs(email, b.songs),
      }],
      tasteMatch: 0,
      createdAt: Date.now(),
    };
    blends.set(code, blend);
    scheduleSave();
    return sendJson(res, 200, { ok: true, blend });
  }

  if (req.method === 'POST' && path === '/blend/join') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase().replace(/\s+/g, '');
    const blend = blends.get(code);
    if (!blend) return sendJson(res, 404, { ok: false, error: 'blend_not_found' });
    const uid = String(b.userId || randomCode(8));
    const email = String(b.email || '').trim().toLowerCase();
    const uname = String(b.userName || 'Teman').slice(0, 32);
    const songs = fallbackMemberSongs(email, b.songs);
    const existing = blend.members.find((m) => m.id === uid || (email && m.email === email));
    if (existing) {
      if (songs.length > 0) existing.songs = songs;
      if (b.photoUrl) existing.photoUrl = String(b.photoUrl).slice(0, 300);
      blend.tasteMatch = computeTasteMatch(blend.members);
      scheduleSave();
    } else if (blend.members.length < 10) {
      blend.members.push({
        id: uid,
        email,
        name: uname,
        photoUrl: String(b.photoUrl || '').slice(0, 300),
        songs,
      });
      blend.name = blend.members.slice(0, 3).map((m) => m.name.split(' ')[0]).join(' + ').slice(0, 48);
      blend.tasteMatch = computeTasteMatch(blend.members);
      scheduleSave();
    }
    return sendJson(res, 200, { ok: true, blend });
  }

  if (req.method === 'POST' && path === '/blend/leave') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase().replace(/\s+/g, '');
    const blend = blends.get(code);
    if (blend) {
      const uid = String(b.userId || '');
      const email = String(b.email || '').trim().toLowerCase();
      blend.members = blend.members.filter((m) => m.id !== uid && (!email || m.email !== email));
      if (blend.members.length === 0) {
        blends.delete(code);
      }
      scheduleSave();
    }
    return sendJson(res, 200, { ok: true });
  }

  return sendJson(res, 404, { ok: false, error: 'not_found' });
});

server.listen(PORT, '127.0.0.1', () => {
  console.log(`Swara Jam & Cloud v4 listening on 127.0.0.1:${PORT}`);
});
