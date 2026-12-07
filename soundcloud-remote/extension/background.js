// Сервис-воркер: держит связь с локальным сервером и передаёт команды во вкладку SoundCloud.
'use strict';

const DEFAULT_PORT = 8787;
const SC_HOME = 'https://soundcloud.com/discover';

let ws = null;
let wsReady = false;
let reconnectTimer = null;
let port = DEFAULT_PORT;

// tabId -> { port, state, list, playingAt, seenAt }
const tabs = new Map();
let targetTabId = null;

// ---------- связь с сервером ----------
async function loadPort() {
  try {
    const { serverPort } = await chrome.storage.local.get('serverPort');
    if (serverPort) port = Number(serverPort) || DEFAULT_PORT;
  } catch (_) {}
}

function connect() {
  if (ws && (ws.readyState === WebSocket.OPEN || ws.readyState === WebSocket.CONNECTING)) return;
  clearTimeout(reconnectTimer);
  let sock;
  try {
    sock = new WebSocket(`ws://127.0.0.1:${port}/ws?role=player`);
  } catch (_) {
    scheduleReconnect();
    return;
  }
  ws = sock;
  sock.onopen = () => {
    wsReady = true;
    sendPlayerInfo();
    const t = target();
    if (t) {
      if (t.state) send({ type: 'state', state: t.state });
      if (t.list) send({ type: 'list', list: t.list });
    }
  };
  sock.onmessage = (ev) => {
    let msg;
    try {
      msg = JSON.parse(ev.data);
    } catch (_) {
      return;
    }
    if (msg.type === 'cmd') handleCommand(msg);
    else if (msg.type === 'phoneJoined') {
      const t = target();
      if (t && t.port) t.port.postMessage({ type: 'cmd', cmd: 'refresh' });
    }
  };
  sock.onclose = () => {
    if (ws === sock) {
      ws = null;
      wsReady = false;
    }
    scheduleReconnect();
  };
  sock.onerror = () => {};
}

function scheduleReconnect() {
  clearTimeout(reconnectTimer);
  reconnectTimer = setTimeout(connect, 3000);
}

function send(obj) {
  if (ws && wsReady && ws.readyState === WebSocket.OPEN) ws.send(JSON.stringify(obj));
}

function sendPlayerInfo() {
  send({ type: 'player', tabs: tabs.size });
}

// ---------- вкладки ----------
function target() {
  return targetTabId != null ? tabs.get(targetTabId) : null;
}

function pickTarget() {
  let best = null;
  let bestScore = -1;
  for (const [id, t] of tabs) {
    // Играющая вкладка важнее всего, затем недавно игравшая, затем недавно открытая.
    const score = (t.state && t.state.playing ? 4e15 : 0) + (t.playingAt || 0) * 2 + (t.seenAt || 0) / 1e3;
    if (score > bestScore) {
      bestScore = score;
      best = id;
    }
  }
  if (best !== targetTabId) {
    targetTabId = best;
    const t = target();
    if (t) {
      if (t.state) send({ type: 'state', state: t.state });
      if (t.list) send({ type: 'list', list: t.list });
    }
  }
}

chrome.runtime.onConnect.addListener((p) => {
  if (p.name !== 'sc' || !p.sender || !p.sender.tab) return;
  const tabId = p.sender.tab.id;
  tabs.set(tabId, { port: p, state: null, list: null, playingAt: 0, seenAt: Date.now() });
  pickTarget();
  sendPlayerInfo();
  connect();

  p.onMessage.addListener((msg) => {
    const t = tabs.get(tabId);
    if (!t) return;
    if (msg.type === 'state') {
      t.state = msg.state;
      if (msg.state && msg.state.playing) t.playingAt = Date.now();
      const prev = targetTabId;
      pickTarget();
      if (tabId === targetTabId && prev === targetTabId) send({ type: 'state', state: msg.state });
    } else if (msg.type === 'list') {
      t.list = msg.list;
      if (tabId === targetTabId) send({ type: 'list', list: msg.list });
    } else if (msg.type === 'toast') {
      send({ type: 'toast', text: msg.text });
    }
  });

  p.onDisconnect.addListener(() => {
    const t = tabs.get(tabId);
    if (t && t.port === p) tabs.delete(tabId);
    if (targetTabId === tabId) targetTabId = null;
    pickTarget();
    sendPlayerInfo();
  });
});

// ---------- команды с телефона ----------
async function handleCommand(msg) {
  const t = target();
  if (t && t.port) {
    try {
      t.port.postMessage(msg);
      return;
    } catch (_) {}
  }
  // Вкладки SoundCloud нет — откроем её сами.
  let url = SC_HOME;
  if (msg.cmd === 'search' && msg.q) url = 'https://soundcloud.com/search/sounds?q=' + encodeURIComponent(msg.q);
  else if (msg.cmd === 'nav' && typeof msg.path === 'string' && msg.path.startsWith('/')) url = 'https://soundcloud.com' + msg.path;
  const existing = await chrome.tabs.query({ url: 'https://soundcloud.com/*' });
  if (existing.length) {
    // Вкладка есть, но скрипт в ней ещё не загружен (например, открыта до установки расширения).
    chrome.tabs.reload(existing[0].id);
    send({ type: 'toast', text: 'Перезагружаю вкладку SoundCloud…' });
  } else {
    chrome.tabs.create({ url, active: false });
    send({ type: 'toast', text: 'Открываю SoundCloud на ПК…' });
  }
}

// ---------- запуск и пробуждение ----------
chrome.alarms.create('keepalive', { periodInMinutes: 0.5 });
chrome.alarms.onAlarm.addListener(() => connect());
chrome.runtime.onStartup.addListener(() => connect());
chrome.runtime.onInstalled.addListener(async () => {
  // Подключаемся к уже открытым вкладкам SoundCloud без перезагрузки.
  const list = await chrome.tabs.query({ url: 'https://soundcloud.com/*' });
  for (const tab of list) {
    chrome.scripting?.executeScript?.({ target: { tabId: tab.id }, files: ['content.js'] }).catch(() => {});
  }
});
chrome.storage.onChanged.addListener((changes) => {
  if (changes.serverPort) {
    port = Number(changes.serverPort.newValue) || DEFAULT_PORT;
    if (ws) ws.close();
    connect();
  }
});

// Попап спрашивает статус.
chrome.runtime.onMessage.addListener((msg, _sender, reply) => {
  if (msg && msg.type === 'status') {
    reply({ connected: wsReady, port, tabs: tabs.size, state: target() ? target().state : null });
  }
});

loadPort().then(connect);
