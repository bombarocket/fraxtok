#!/usr/bin/env node
// SoundCloud Remote — сервер-посредник между расширением Chrome на ПК и пультом на телефоне.
// Без зависимостей: нужен только Node.js 18+.
'use strict';

const http = require('http');
const fs = require('fs');
const os = require('os');
const path = require('path');
const crypto = require('crypto');
const qr = require('./qr');

const PORT = Number(process.env.PORT || process.argv[2] || 8787);
const PUBLIC_DIR = path.join(__dirname, 'public');
const WS_GUID = '258EAFA5-E914-47DA-95CA-C5AB0DC85B11';

// ---------- состояние ----------
const phones = new Set();
const players = []; // самый свежий плеер — последний
let lastState = null;
let lastList = null;
let playerInfo = { tabs: 0 };

// ---------- HTTP ----------
const MIME = {
  '.html': 'text/html; charset=utf-8',
  '.js': 'application/javascript; charset=utf-8',
  '.css': 'text/css; charset=utf-8',
  '.json': 'application/json; charset=utf-8',
  '.webmanifest': 'application/manifest+json; charset=utf-8',
  '.svg': 'image/svg+xml',
  '.png': 'image/png',
};

const server = http.createServer((req, res) => {
  const url = new URL(req.url, 'http://x');
  if (url.pathname === '/api/info') {
    res.writeHead(200, {
      'Content-Type': MIME['.json'],
      'Access-Control-Allow-Origin': '*',
      'Cache-Control': 'no-store',
    });
    res.end(JSON.stringify({ urls: phoneUrls(), port: PORT, phones: phones.size, player: players.length > 0 }));
    return;
  }
  let file = url.pathname === '/' ? '/index.html' : url.pathname;
  file = path.normalize(file).replace(/^([/\\])+/, '');
  const full = path.join(PUBLIC_DIR, file);
  if (!full.startsWith(PUBLIC_DIR)) {
    res.writeHead(403);
    res.end();
    return;
  }
  fs.readFile(full, (err, data) => {
    if (err) {
      res.writeHead(404, { 'Content-Type': 'text/plain; charset=utf-8' });
      res.end('Not found');
      return;
    }
    res.writeHead(200, { 'Content-Type': MIME[path.extname(full)] || 'application/octet-stream', 'Cache-Control': 'no-cache' });
    res.end(data);
  });
});

// ---------- WebSocket (RFC 6455, минимальная реализация) ----------
server.on('upgrade', (req, socket) => {
  const url = new URL(req.url, 'http://x');
  const key = req.headers['sec-websocket-key'];
  if (url.pathname !== '/ws' || !key) {
    socket.destroy();
    return;
  }
  const role = url.searchParams.get('role') === 'player' ? 'player' : 'phone';
  // Плеером (расширением) может быть только этот же компьютер.
  if (role === 'player' && !isLoopback(socket.remoteAddress)) {
    socket.end('HTTP/1.1 403 Forbidden\r\n\r\n');
    return;
  }
  const accept = crypto.createHash('sha1').update(key + WS_GUID).digest('base64');
  socket.write(
    'HTTP/1.1 101 Switching Protocols\r\n' +
      'Upgrade: websocket\r\n' +
      'Connection: Upgrade\r\n' +
      `Sec-WebSocket-Accept: ${accept}\r\n\r\n`
  );
  socket.setNoDelay(true);
  const conn = makeConn(socket, role);
  if (role === 'player') onPlayerOpen(conn);
  else onPhoneOpen(conn);
});

function makeConn(socket, role) {
  const conn = { socket, role, alive: true, buf: Buffer.alloc(0), frags: [], onmessage: null, onclose: null, closed: false };
  conn.send = (obj) => {
    if (conn.closed) return;
    const data = Buffer.from(typeof obj === 'string' ? obj : JSON.stringify(obj));
    socket.write(Buffer.concat([frameHeader(0x1, data.length), data]));
  };
  conn.close = () => {
    if (conn.closed) return;
    try {
      socket.write(Buffer.from([0x88, 0x00]));
    } catch (_) {}
    socket.end();
    finish();
  };
  const finish = () => {
    if (conn.closed) return;
    conn.closed = true;
    if (conn.onclose) conn.onclose();
  };
  socket.on('data', (chunk) => {
    conn.buf = Buffer.concat([conn.buf, chunk]);
    try {
      parseFrames(conn);
    } catch (e) {
      socket.destroy();
    }
  });
  socket.on('close', finish);
  socket.on('error', finish);
  return conn;
}

function frameHeader(opcode, len) {
  if (len < 126) return Buffer.from([0x80 | opcode, len]);
  if (len < 65536) {
    const h = Buffer.alloc(4);
    h[0] = 0x80 | opcode;
    h[1] = 126;
    h.writeUInt16BE(len, 2);
    return h;
  }
  const h = Buffer.alloc(10);
  h[0] = 0x80 | opcode;
  h[1] = 127;
  h.writeBigUInt64BE(BigInt(len), 2);
  return h;
}

function parseFrames(conn) {
  for (;;) {
    const b = conn.buf;
    if (b.length < 2) return;
    const fin = (b[0] & 0x80) !== 0;
    const opcode = b[0] & 0x0f;
    const masked = (b[1] & 0x80) !== 0;
    let len = b[1] & 0x7f;
    let off = 2;
    if (len === 126) {
      if (b.length < 4) return;
      len = b.readUInt16BE(2);
      off = 4;
    } else if (len === 127) {
      if (b.length < 10) return;
      len = Number(b.readBigUInt64BE(2));
      off = 10;
    }
    if (len > 4 * 1024 * 1024) throw new Error('frame too large');
    const maskLen = masked ? 4 : 0;
    if (b.length < off + maskLen + len) return;
    let payload = b.subarray(off + maskLen, off + maskLen + len);
    if (masked) {
      const mask = b.subarray(off, off + 4);
      payload = Buffer.from(payload);
      for (let i = 0; i < payload.length; i++) payload[i] ^= mask[i & 3];
    }
    conn.buf = b.subarray(off + maskLen + len);

    if (opcode === 0x8) {
      conn.close();
      return;
    } else if (opcode === 0x9) {
      conn.socket.write(Buffer.concat([frameHeader(0xa, payload.length), payload]));
    } else if (opcode === 0xa) {
      conn.alive = true;
    } else if (opcode === 0x1 || opcode === 0x2 || opcode === 0x0) {
      conn.frags.push(payload);
      if (fin) {
        const text = Buffer.concat(conn.frags).toString('utf8');
        conn.frags = [];
        conn.alive = true;
        let msg;
        try {
          msg = JSON.parse(text);
        } catch (_) {
          continue;
        }
        if (conn.onmessage) conn.onmessage(msg);
      }
    }
  }
}

// ---------- логика ----------
function currentPlayer() {
  return players[players.length - 1] || null;
}

function phoneStatus() {
  return { type: 'status', pc: players.length > 0, tabs: playerInfo.tabs || 0 };
}

function broadcastPhones(obj) {
  const data = JSON.stringify(obj);
  for (const p of phones) p.send(data);
}

function onPhoneOpen(conn) {
  phones.add(conn);
  log(`📱 Телефон подключён (${phones.size})`);
  conn.send(phoneStatus());
  if (lastState) conn.send({ type: 'state', state: lastState });
  if (lastList) conn.send({ type: 'list', list: lastList });
  const pl = currentPlayer();
  if (pl) pl.send({ type: 'phoneJoined' });
  conn.onmessage = (msg) => {
    if (msg.type === 'cmd') {
      const player = currentPlayer();
      if (player) player.send(msg);
      else conn.send({ type: 'toast', text: 'Расширение в Chrome не подключено к серверу' });
    }
  };
  conn.onclose = () => {
    phones.delete(conn);
    log(`📱 Телефон отключён (${phones.size})`);
  };
}

function onPlayerOpen(conn) {
  players.push(conn);
  log('💻 Расширение Chrome подключено');
  broadcastPhones(phoneStatus());
  conn.onmessage = (msg) => {
    if (conn !== currentPlayer()) return;
    switch (msg.type) {
      case 'state':
        lastState = msg.state;
        broadcastPhones({ type: 'state', state: lastState });
        break;
      case 'list':
        lastList = msg.list;
        broadcastPhones({ type: 'list', list: lastList });
        break;
      case 'player':
        playerInfo = { tabs: msg.tabs || 0 };
        if (!playerInfo.tabs) {
          lastState = null;
          lastList = null;
        }
        broadcastPhones(phoneStatus());
        break;
      case 'toast':
        broadcastPhones({ type: 'toast', text: String(msg.text || '') });
        break;
    }
  };
  conn.onclose = () => {
    const i = players.indexOf(conn);
    if (i >= 0) players.splice(i, 1);
    log('💻 Расширение Chrome отключено');
    if (!players.length) {
      playerInfo = { tabs: 0 };
      lastState = null;
      lastList = null;
    }
    broadcastPhones(phoneStatus());
  };
}

// Пинг: держит сервис-воркер расширения живым и чистит мёртвые соединения.
setInterval(() => {
  for (const c of [...phones, ...players]) {
    if (!c.alive) {
      c.socket.destroy();
      continue;
    }
    c.alive = false;
    try {
      c.socket.write(Buffer.from([0x89, 0x00]));
    } catch (_) {}
  }
  for (const p of players) p.send({ type: 'ping' });
}, 20000);

// ---------- утилиты ----------
function isLoopback(addr) {
  return addr === '127.0.0.1' || addr === '::1' || addr === '::ffff:127.0.0.1';
}

function lanAddresses() {
  const out = [];
  for (const [name, list] of Object.entries(os.networkInterfaces())) {
    for (const a of list || []) {
      if (a.family !== 'IPv4' && a.family !== 4) continue;
      if (a.internal) continue;
      out.push({ name, address: a.address });
    }
  }
  const score = (x) => {
    const n = x.name.toLowerCase();
    if (/virtual|vbox|vmware|vethernet|wsl|docker|hyper-v|tailscale|zerotier|loopback/.test(n)) return 3;
    if (x.address.startsWith('192.168.')) return 0;
    if (x.address.startsWith('10.')) return 1;
    return 2;
  };
  return out.sort((a, b) => score(a) - score(b)).map((x) => x.address);
}

function phoneUrls() {
  return lanAddresses().map((ip) => `http://${ip}:${PORT}/`);
}

function log(s) {
  const t = new Date().toLocaleTimeString();
  console.log(`[${t}] ${s}`);
}

server.on('error', (e) => {
  if (e.code === 'EADDRINUSE') {
    console.error(`Порт ${PORT} уже занят. Возможно, сервер уже запущен. Другой порт: node server.js 8788`);
  } else {
    console.error(e);
  }
  process.exit(1);
});

server.listen(PORT, '0.0.0.0', () => {
  const urls = phoneUrls();
  console.log('');
  console.log('  SoundCloud Remote запущен');
  console.log('  ─────────────────────────');
  if (!urls.length) {
    console.log('  Не нашёл адрес в локальной сети. Проверьте, что ПК подключён к Wi-Fi/роутеру.');
  } else {
    console.log('  Откройте на телефоне (он должен быть в той же Wi-Fi сети):');
    for (const u of urls) console.log('    ' + u);
    console.log('');
    try {
      console.log(qr.toTerminal(urls[0]));
    } catch (_) {}
    console.log('  Или наведите камеру телефона на QR-код выше.');
  }
  console.log('');
  console.log('  Окно не закрывайте, пока пользуетесь пультом.');
  console.log('');
});
