'use strict';

const $ = (id) => document.getElementById(id);

async function getPort() {
  const { serverPort } = await chrome.storage.local.get('serverPort');
  return Number(serverPort) || 8787;
}

async function refresh() {
  const port = await getPort();
  $('port').value = port;

  let info = null;
  try {
    const r = await fetch(`http://127.0.0.1:${port}/api/info`, { cache: 'no-store' });
    info = await r.json();
  } catch (_) {}

  let status = null;
  try {
    status = await chrome.runtime.sendMessage({ type: 'status' });
  } catch (_) {}

  if (!info) {
    $('srvDot').className = 'dot bad';
    $('srvText').textContent = 'Сервер не запущен';
    $('help').style.display = '';
    $('qrBox').style.display = 'none';
    $('urlBox').style.display = 'none';
  } else {
    $('srvDot').className = status && status.connected ? 'dot ok' : 'dot';
    $('srvText').textContent = status && status.connected ? `Сервер работает · телефонов: ${info.phones}` : 'Сервер найден, подключаюсь…';
    $('help').style.display = 'none';
    if (info.urls && info.urls.length) {
      const url = info.urls[0];
      $('qrBox').style.display = 'block';
      $('urlBox').style.display = '';
      QR.toCanvas($('qr'), url, 6);
      $('url').textContent = url;
      $('urlsMore').textContent = info.urls.length > 1 ? 'Если не открывается, попробуйте: ' + info.urls.slice(1).join(', ') : '';
    } else {
      $('urlBox').style.display = '';
      $('url').textContent = 'Не найден адрес в локальной сети';
    }
  }

  const tabs = status ? status.tabs : 0;
  $('tabDot').className = tabs ? 'dot ok' : 'dot';
  $('tabText').textContent = tabs ? `Вкладка SoundCloud найдена${status.state && status.state.title ? ': ' + status.state.title : ''}` : 'Откройте soundcloud.com в этом браузере';
}

$('save').onclick = async () => {
  const v = Number($('port').value);
  if (v > 0 && v < 65536) {
    await chrome.storage.local.set({ serverPort: v });
    setTimeout(refresh, 500);
  }
};

refresh();
setInterval(refresh, 2000);
