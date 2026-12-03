#!/usr/bin/env node
/**
 * Swara Jam (Dengar Bersama BETA) — Zero-Dependency Lightweight Relay Server
 * Runs on 127.0.0.1:3605 behind Nginx at https://swaraapp.my.id/swara-jam
 * Only exchanges tiny JSON metadata (~200 bytes) — zero audio bandwidth, Rp 0 extra cost.
 */
const http = require('http');

const PORT = Number(process.env.SWARA_JAM_PORT || 3605);
const ROOM_TTL_MS = 30 * 60 * 1000;
const MEMBER_TTL_MS = 20 * 1000;

const rooms = new Map();

function randomCode() {
  const chars = 'ABCDEFGHJKLMNPQRSTUVWXYZ23456789';
  let out = '';
  for (let i = 0; i < 6; i++) out += chars[Math.floor(Math.random() * chars.length)];
  return out;
}

function readJson(req) {
  return new Promise((resolve) => {
    let raw = '';
    req.on('data', (c) => {
      raw += c;
      if (raw.length > 65536) req.destroy();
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
    'Access-Control-Allow-Methods': 'GET,POST,OPTIONS',
    'Access-Control-Allow-Headers': 'Content-Type',
  });
  res.end(body);
}

function pruneRoom(room) {
  const now = Date.now();
  for (const [id, m] of room.members.entries()) {
    if (now - m.lastSeen > MEMBER_TTL_MS) room.members.delete(id);
  }
}

function serializeRoom(room) {
  pruneRoom(room);
  return {
    code: room.code,
    hostId: room.hostId,
    hostName: room.hostName,
    allowGuestQueue: room.allowGuestQueue,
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
    })),
    pendingAdds: room.pendingAdds || [],
  };
}

setInterval(() => {
  const now = Date.now();
  for (const [code, room] of rooms.entries()) {
    if (now - room.lastActivity > ROOM_TTL_MS) rooms.delete(code);
  }
}, 60 * 1000);

const server = http.createServer(async (req, res) => {
  if (req.method === 'OPTIONS') return sendJson(res, 200, { ok: true });
  const url = new URL(req.url, `http://127.0.0.1:${PORT}`);
  const path = url.pathname.replace(/^\/swara-jam/, '') || '/';

  if (req.method === 'GET' && path === '/health') {
    return sendJson(res, 200, { ok: true, rooms: rooms.size });
  }

  if (req.method === 'POST' && path === '/create') {
    const body = await readJson(req);
    let code = randomCode();
    while (rooms.has(code)) code = randomCode();
    const hostId = String(body.memberId || randomCode());
    const hostName = String(body.name || 'Host').slice(0, 32);
    const now = Date.now();
    const room = {
      code,
      hostId,
      hostName,
      allowGuestQueue: true,
      trackId: String(body.trackId || ''),
      trackTitle: String(body.trackTitle || ''),
      trackArtist: String(body.trackArtist || ''),
      trackThumb: String(body.trackThumb || ''),
      isPlaying: !!body.isPlaying,
      positionMs: Number(body.positionMs || 0),
      updatedAt: now,
      lastActivity: now,
      members: new Map([[hostId, { id: hostId, name: hostName, lastSeen: now }]]),
      pendingAdds: [],
    };
    rooms.set(code, room);
    return sendJson(res, 200, { ok: true, room: serializeRoom(room) });
  }

  if (req.method === 'POST' && path === '/join') {
    const body = await readJson(req);
    const code = String(body.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'not_found' });
    const memberId = String(body.memberId || randomCode());
    const name = String(body.name || 'Teman').slice(0, 32);
    const now = Date.now();
    room.members.set(memberId, { id: memberId, name, lastSeen: now });
    room.lastActivity = now;
    return sendJson(res, 200, { ok: true, room: serializeRoom(room) });
  }

  if (req.method === 'POST' && path === '/state') {
    const body = await readJson(req);
    const code = String(body.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (!room) return sendJson(res, 404, { ok: false, error: 'not_found' });
    const now = Date.now();
    const memberId = String(body.memberId || '');
    const name = String(body.name || '');
    if (memberId) {
      room.members.set(memberId, {
        id: memberId,
        name: name || room.members.get(memberId)?.name || 'Teman',
        lastSeen: now,
      });
    }
    if (memberId === room.hostId) {
      if (typeof body.trackId === 'string') room.trackId = body.trackId;
      if (typeof body.trackTitle === 'string') room.trackTitle = body.trackTitle;
      if (typeof body.trackArtist === 'string') room.trackArtist = body.trackArtist;
      if (typeof body.trackThumb === 'string') room.trackThumb = body.trackThumb;
      if (typeof body.isPlaying === 'boolean') room.isPlaying = body.isPlaying;
      if (typeof body.positionMs === 'number') room.positionMs = body.positionMs;
      if (typeof body.allowGuestQueue === 'boolean') room.allowGuestQueue = body.allowGuestQueue;
      room.updatedAt = now;
    }
    room.lastActivity = now;
    return sendJson(res, 200, { ok: true, room: serializeRoom(room) });
  }

  if (req.method === 'POST' && path === '/leave') {
    const body = await readJson(req);
    const code = String(body.code || '').trim().toUpperCase();
    const room = rooms.get(code);
    if (room) {
      const memberId = String(body.memberId || '');
      if (memberId === room.hostId) {
        rooms.delete(code);
      } else {
        room.members.delete(memberId);
      }
    }
    return sendJson(res, 200, { ok: true });
  }

  return sendJson(res, 404, { ok: false });
});

server.listen(PORT, '127.0.0.1', () => {
  console.log(`Swara Jam Relay listening on http://127.0.0.1:${PORT}`);
});
