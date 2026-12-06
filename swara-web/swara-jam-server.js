#!/usr/bin/env node
/**
 * Swara Jam v3 (Dengar Bersama + Obrolan Umum + Titik Temu Blend + Admin Stats)
 * Zero-Dependency Lightweight Relay Server on 127.0.0.1:3605 behind Nginx (/swara-jam & /jam)
 */
const http = require('http');

const PORT = Number(process.env.SWARA_JAM_PORT || 3605);
const ROOM_TTL_MS = 30 * 60 * 1000;
const MEMBER_TTL_MS = 25 * 1000;
const ONLINE_TTL_MS = 60 * 1000;
const MAX_CHAT_MESSAGES = 80;

const rooms = new Map();
const blends = new Map();
const publicChat = [];
const onlineUsers = new Map();
const claimedUsernames = new Map(); // username -> email

function randomCode(len = 6) {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let out = '';
  for (let i = 0; i < len; i++) out += chars[Math.floor(Math.random() * chars.length)];
  return out;
}

function readJson(req) {
  return new Promise((resolve) => {
    let raw = '';
    req.on('data', (c) => {
      raw += c;
      if (raw.length > 131072) req.destroy();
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

function pruneRoom(room) {
  const now = Date.now();
  for (const [id, m] of room.members.entries()) {
    if (now - m.lastSeen > MEMBER_TTL_MS) room.members.delete(id);
  }
}

function pruneOnline() {
  const now = Date.now();
  for (const [id, ts] of onlineUsers.entries()) {
    if (now - ts > ONLINE_TTL_MS) onlineUsers.delete(id);
  }
}

function serializeRoom(room) {
  pruneRoom(room);
  return {
    code: room.code,
    name: room.name || `Ruang ${room.hostName}`,
    hostId: room.hostId,
    hostName: room.hostName,
    allowGuestQueue: room.queuePolicy !== 'HOST_ONLY',
    queuePolicy: room.queuePolicy || 'ALL',
    allowedMemberIds: Array.from(room.allowedMemberIds || []),
    trackId: room.trackId || '',
    trackTitle: room.trackTitle || '',
    trackArtist: room.trackArtist || '',
    trackThumb: room.trackThumb || '',
    isPlaying: !!room.isPlaying,
    positionMs: Number(room.positionMs || 0),
    updatedAt: Number(room.updatedAt || Date.now()),
    serverNow: Date.now(),
    members: Array.from(room.members.values()).map((m) => ({
      id: m.id,
      name: m.name,
      isHost: m.id === room.hostId,
      canQueue: room.queuePolicy === 'ALL' || m.id === room.hostId || (room.allowedMemberIds && room.allowedMemberIds.has(m.id)),
    })),
    pendingAdds: room.pendingAdds || [],
    roomChat: room.roomChat || [],
    isPublic: room.isPublic !== false,
    allCanControl: !!room.allCanControl,
  };
}

setInterval(() => {
  const now = Date.now();
  for (const [code, room] of rooms.entries()) {
    pruneRoom(room);
    if (now - room.lastActivity > ROOM_TTL_MS || room.members.size === 0 && now - room.lastActivity > 60000) {
      rooms.delete(code);
    }
  }
  pruneOnline();
}, 30000);

const server = http.createServer(async (req, res) => {
  if (req.method === 'OPTIONS') return sendJson(res, 200, { ok: true });

  const url = new URL(req.url, `http://127.0.0.1:${PORT}`);
  const path = url.pathname.replace(/^\/swara-jam/, '') || '/';

  // Deep-link landing redirect: /jam/ABC123 -> swara://jam/ABC123
  if (req.method === 'GET' && path.startsWith('/jam/')) {
    const code = decodeURIComponent(path.slice(5)).toUpperCase().replace(/[^A-Z0-9]/g, '').slice(0, 8);
    const html = `<!doctype html><html lang="id"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1"><title>Swara Dengar Bersama — ${code}</title><meta http-equiv="refresh" content="0;url=swara://jam/${code}"><style>body{margin:0;background:#0a0a0d;color:#fff;font-family:system-ui,sans-serif;display:grid;place-items:center;min-height:100vh;text-align:center;padding:24px}.card{background:#14141a;border:1px solid #262630;border-radius:24px;padding:32px;max-width:380px}a{display:inline-block;margin-top:16px;background:#fff;color:#000;padding:12px 24px;border-radius:999px;font-weight:700;text-decoration:none}</style></head><body><div class="card"><h2>Swara Dengar Bersama</h2><p>Kode Ruang: <strong>${code}</strong></p><a href="swara://jam/${code}">Buka di Aplikasi Swara</a></div></body></html>`;
    res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' });
    return res.end(html);
  }

  // Health & Admin stats
  if (req.method === 'GET' && (path === '/health' || path === '/admin/stats')) {
    pruneOnline();
    const activeRooms = Array.from(rooms.values()).map((r) => {
      pruneRoom(r);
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
      if (room.members.size > 0) {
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

  // Public Chat GET & POST
  if (req.method === 'GET' && path === '/chat') {
    const uid = url.searchParams.get('userId');
    if (uid) onlineUsers.set(uid, Date.now());
    pruneOnline();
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
      text,
      roomCode,
      roomName: String(b.roomName || '').slice(0, 48),
      trackTitle: String(b.trackTitle || '').slice(0, 64),
      trackArtist: String(b.trackArtist || '').slice(0, 64),
      trackThumb: String(b.trackThumb || '').slice(0, 256),
      ts: Date.now(),
    };
    publicChat.push(msg);
    if (publicChat.length > MAX_CHAT_MESSAGES) publicChat.splice(0, publicChat.length - MAX_CHAT_MESSAGES);
    return sendJson(res, 200, { ok: true, message: msg, onlineCount: Math.max(onlineUsers.size, 1) });
  }

  // Admin delete room or chat message
  if (req.method === 'POST' && path === '/admin/delete-room') {
    const b = await readJson(req);
    const code = String(b.code || '').toUpperCase();
    rooms.delete(code);
    return sendJson(res, 200, { ok: true });
  }
  if (req.method === 'POST' && path === '/admin/clear-chat') {
    publicChat.length = 0;
    return sendJson(res, 200, { ok: true });
  }

  // Unique username claim (1 account = 1 unique @username)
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
    return sendJson(res, 200, { ok: true, username: uname });
  }

  // Room-scoped chat message
  if (req.method === 'POST' && path === '/room-chat') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    if (!room.roomChat) room.roomChat = [];
    const text = String(b.text || '').trim().slice(0, 200);
    if (text) {
      room.roomChat.push({
        id: `${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
        userId: String(b.userId || ''),
        userName: String(b.userName || 'Teman').slice(0, 32),
        text,
        ts: Date.now(),
      });
      if (room.roomChat.length > 40) room.roomChat.shift();
    }
    return sendJson(res, 200, { ok: true });
  }

  // Create Jam Room
  if (req.method === 'POST' && path === '/create') {
    const b = await readJson(req);
    let code = randomCode(6);
    while (rooms.has(code)) code = randomCode(6);
    const hostId = String(b.userId || randomCode(8));
    const hostName = String(b.userName || 'Host').trim().slice(0, 32) || 'Host';
    const roomName = String(b.roomName || `Ruang ${hostName}`).trim().slice(0, 48);
    onlineUsers.set(hostId, Date.now());
    const room = {
      code,
      name: roomName,
      hostId,
      hostName,
      queuePolicy: b.queuePolicy || (b.allowGuestQueue === false ? 'HOST_ONLY' : 'ALL'),
      allowedMemberIds: new Set(),
      trackId: b.trackId || '',
      trackTitle: b.trackTitle || '',
      trackArtist: b.trackArtist || '',
      trackThumb: b.trackThumb || '',
      isPlaying: !!b.isPlaying,
      positionMs: Number(b.positionMs || 0),
      updatedAt: Date.now(),
      lastActivity: Date.now(),
      members: new Map([[hostId, { id: hostId, name: hostName, lastSeen: Date.now() }]]),
      pendingAdds: [],
    };
    rooms.set(code, room);
    return sendJson(res, 200, { ok: true, room: serializeRoom(room) });
  }

  // Join Jam Room
  if (req.method === 'POST' && path === '/join') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    const userId = String(b.userId || randomCode(8));
    const userName = String(b.userName || 'Teman').trim().slice(0, 32) || 'Teman';
    onlineUsers.set(userId, Date.now());
    room.members.set(userId, { id: userId, name: userName, lastSeen: Date.now() });
    room.lastActivity = Date.now();
    return sendJson(res, 200, { ok: true, room: serializeRoom(room) });
  }

  // Sync / Poll Jam Room
  if (req.method === 'POST' && path === '/sync') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    const userId = String(b.userId || '');
    const userName = String(b.userName || 'Teman').trim().slice(0, 32) || 'Teman';
    if (userId) {
      onlineUsers.set(userId, Date.now());
      room.members.set(userId, { id: userId, name: userName, lastSeen: Date.now() });
    }
    if (userId === room.hostId) {
      if (typeof b.trackId === 'string') room.trackId = b.trackId;
      if (typeof b.trackTitle === 'string') room.trackTitle = b.trackTitle;
      if (typeof b.trackArtist === 'string') room.trackArtist = b.trackArtist;
      if (typeof b.trackThumb === 'string') room.trackThumb = b.trackThumb;
      if (typeof b.isPlaying === 'boolean') room.isPlaying = b.isPlaying;
      if (typeof b.positionMs === 'number') room.positionMs = b.positionMs;
      if (typeof b.queuePolicy === 'string') room.queuePolicy = b.queuePolicy;
      if (Array.isArray(b.allowedMemberIds)) room.allowedMemberIds = new Set(b.allowedMemberIds.map(String));
      if (typeof b.allowGuestQueue === 'boolean' && !b.queuePolicy) {
        room.queuePolicy = b.allowGuestQueue ? 'ALL' : 'HOST_ONLY';
      }
      room.updatedAt = Date.now();
    }
    room.lastActivity = Date.now();
    return sendJson(res, 200, { ok: true, room: serializeRoom(room) });
  }

  // Queue add (respects host queuePolicy!)
  if (req.method === 'POST' && path === '/queue-add') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'room_not_found' });
    const uid = String(b.userId || '');
    const allowed =
      uid === room.hostId ||
      room.queuePolicy === 'ALL' ||
      (room.queuePolicy === 'SELECTED' && room.allowedMemberIds && room.allowedMemberIds.has(uid));
    if (!allowed) return sendJson(res, 403, { ok: false, error: 'queue_not_allowed' });
    if (b.trackId) {
      room.pendingAdds.push({
        id: `${Date.now()}_${Math.random().toString(36).slice(2, 6)}`,
        trackId: String(b.trackId),
        trackTitle: String(b.trackTitle || ''),
        addedBy: String(b.userName || 'Teman'),
      });
      if (room.pendingAdds.length > 20) room.pendingAdds.shift();
    }
    room.lastActivity = Date.now();
    return sendJson(res, 200, { ok: true, room: serializeRoom(room) });
  }

  // Leave Jam Room
  if (req.method === 'POST' && path === '/leave') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (room && b.userId) {
      room.members.delete(String(b.userId));
      if (String(b.userId) === room.hostId) rooms.delete(code);
    }
    return sendJson(res, 200, { ok: true });
  }

  // Titik Temu (Blend) create / join
  if (req.method === 'POST' && path === '/blend/create') {
    const b = await readJson(req);
    const code = randomCode(8);
    const blend = {
      code,
      members: [{ id: String(b.userId || randomCode(8)), name: String(b.userName || 'Kamu').slice(0, 32), songs: Array.isArray(b.songs) ? b.songs.slice(0, 15) : [] }],
      createdAt: Date.now(),
    };
    blends.set(code, blend);
    return sendJson(res, 200, { ok: true, blend });
  }
  if (req.method === 'POST' && path === '/blend/join') {
    const b = await readJson(req);
    const code = String(b.code || '').trim().toUpperCase().replace(/\s+/g, '');
    const blend = blends.get(code);
    if (!blend) return sendJson(res, 404, { ok: false, error: 'blend_not_found' });
    const uid = String(b.userId || randomCode(8));
    if (!blend.members.some((m) => m.id === uid) && blend.members.length < 10) {
      blend.members.push({ id: uid, name: String(b.userName || 'Teman').slice(0, 32), songs: Array.isArray(b.songs) ? b.songs.slice(0, 15) : [] });
    }
    return sendJson(res, 200, { ok: true, blend });
  }

  return sendJson(res, 404, { ok: false, error: 'not_found' });
});

server.listen(PORT, '127.0.0.1', () => {
  console.log(`Swara Jam v3 listening on 127.0.0.1:${PORT}`);
});
