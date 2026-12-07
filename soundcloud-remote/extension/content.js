// Скрипт во вкладке soundcloud.com: читает состояние плеера и нажимает его кнопки.
(() => {
  'use strict';
  if (window.__scRemoteLoaded) return;
  window.__scRemoteLoaded = true;

  const $ = (s, r = document) => r.querySelector(s);
  const $$ = (s, r = document) => Array.from(r.querySelectorAll(s));

  // ---------- чтение состояния ----------
  function bgImage(el) {
    if (!el) return '';
    const m = /url\(["']?(.*?)["']?\)/.exec(el.style.backgroundImage || '');
    return m ? m[1] : '';
  }

  function bigArt(url, size) {
    return url ? url.replace(/-t\d+x\d+\./, `-t${size}x${size}.`) : '';
  }

  function parseTime(s) {
    if (!s) return 0;
    const parts = s.trim().split(':').map(Number);
    if (parts.some(isNaN)) return 0;
    return parts.reduce((a, b) => a * 60 + b, 0);
  }

  function visibleText(el) {
    if (!el) return '';
    const hidden = $('[aria-hidden="true"]', el);
    return (hidden ? hidden.textContent : el.textContent).trim();
  }

  function readState() {
    const playBtn = $('.playControls__play');
    const titleEl = $('.playbackSoundBadge__titleLink');
    const artistEl = $('.playbackSoundBadge__lightLink');
    const like = $('.playbackSoundBadge__like');
    const shuffle = $('.shuffleControl');
    const repeat = $('.repeatControl');
    const vol = $('.volume__sliderWrapper');
    const volBox = $('.volume');
    const wrap = $('.playbackTimeline__progressWrapper');

    let position = parseTime(visibleText($('.playbackTimeline__timePassed')));
    let duration = parseTime(visibleText($('.playbackTimeline__duration')));
    if (wrap) {
      const now = Number(wrap.getAttribute('aria-valuenow'));
      const max = Number(wrap.getAttribute('aria-valuemax'));
      if (max > 0 && !isNaN(now)) {
        // Единицы (с или мс) определяем по величине.
        const k = max > 36000 || (duration && max > duration * 10) ? 1000 : 1;
        position = now / k;
        duration = max / k;
      }
    }

    let repeatMode = 'none';
    if (repeat) {
      if (repeat.classList.contains('m-one')) repeatMode = 'one';
      else if (repeat.classList.contains('m-all')) repeatMode = 'all';
    }

    let volume = vol ? Number(vol.getAttribute('aria-valuenow')) : 1;
    if (isNaN(volume)) volume = 1;

    let title = '';
    if (titleEl) title = titleEl.getAttribute('title') || visibleText(titleEl);
    let artist = '';
    if (artistEl) artist = artistEl.getAttribute('title') || artistEl.textContent.trim();

    return {
      hasTrack: !!titleEl,
      playing: !!playBtn && playBtn.classList.contains('playing'),
      title,
      artist,
      url: titleEl ? titleEl.href : '',
      art: bigArt(bgImage($('.playbackSoundBadge__avatar span.sc-artwork, .playbackSoundBadge span.sc-artwork')), 500),
      liked: !!like && like.classList.contains('sc-button-selected'),
      canLike: !!like,
      shuffle: !!shuffle && shuffle.classList.contains('m-shuffling'),
      repeat: repeatMode,
      volume: Math.max(0, Math.min(1, volume)),
      muted: !!volBox && (volBox.classList.contains('muted') || volBox.getAttribute('data-level') === '0'),
      position: Math.round(position * 10) / 10,
      duration: Math.round(duration * 10) / 10,
      page: location.pathname + location.search,
      ts: Date.now(),
    };
  }

  // ---------- список треков на странице ----------
  let items = [];

  const CONTAINERS = '.trackItem, .playableTile, .sound, .soundBadge, .fullHero, .listenHero, .compactTrackListItem';

  function describe(btn) {
    const box = btn.closest(CONTAINERS) || btn.parentElement;
    const own = (el) => !box.matches || el.closest(CONTAINERS) === box || !el.closest(CONTAINERS);
    const pick = (sels) => {
      for (const s of sels) {
        // Берём только элементы самого блока, а не вложенных треков плейлиста.
        const el = $$(s, box).find(own);
        if (el) {
          const t = (el.getAttribute('title') || el.textContent || '').trim().replace(/\s+/g, ' ');
          if (t) return { text: t, el };
        }
      }
      return { text: '', el: null };
    };
    const title = pick([
      '.trackItem__trackTitle',
      '.playableTile__mainHeading',
      '.playableTile__heading',
      '.soundTitle__title',
      '.soundTitle__title span',
      '.fullHero__title',
      '.soundBadge__title',
    ]);
    const artist = pick([
      '.trackItem__username',
      '.playableTile__usernameHeading',
      '.playableTile__username',
      '.soundTitle__usernameText',
      '.soundTitle__username',
      '.soundBadge__username',
    ]);
    let titleText = title.text;
    const artEl = $$('span.sc-artwork', box).find(own) || $('span.sc-artwork', box);
    if (!titleText && artEl) titleText = artEl.getAttribute('aria-label') || '';
    if (!titleText) titleText = (box.getAttribute && box.getAttribute('aria-label')) || '';
    const link = title.el && title.el.closest('a') ? title.el.closest('a') : $$('a[href^="/"]', box).find(own);
    let kind = 'track';
    if (box.classList.contains('playlist') || (link && /\/sets\//.test(link.getAttribute('href') || '') && !/\?in=/.test(link.getAttribute('href') || ''))) kind = 'playlist';
    return {
      title: titleText,
      artist: artist.text,
      art: bigArt(bgImage(artEl), 200),
      href: link ? link.getAttribute('href') : '',
      kind,
      nested: !!btn.closest('.trackItem') && !!btn.closest('.sound'),
      playing: btn.classList.contains('sc-button-pause') || btn.getAttribute('title') === 'Pause',
    };
  }

  function scanList() {
    const btns = $$('.sc-button-play').filter((b) => !b.closest('.playControls') && !b.closest('.queue'));
    const seen = new Set();
    items = [];
    const out = [];
    for (const btn of btns) {
      const d = describe(btn);
      if (!d.title) continue;
      const key = d.href + '|' + d.title + '|' + d.nested;
      if (seen.has(key)) continue;
      seen.add(key);
      items.push(btn);
      out.push({ i: items.length - 1, ...d });
    }
    return out;
  }

  function pageTitle() {
    const p = location.pathname;
    const q = new URLSearchParams(location.search).get('q');
    if (p.startsWith('/search')) return q ? `Поиск: ${q}` : 'Поиск';
    if (p === '/you/likes' || /\/likes$/.test(p)) return 'Лайки';
    if (p === '/you/history') return 'История';
    if (p === '/feed' || p === '/stream') return 'Лента';
    if (p === '/discover' || p === '/') return 'Главная';
    if (p.startsWith('/you/library') || p === '/you/sets' || p === '/you/albums') return 'Библиотека';
    const h = $('.fullHero__title, .profileHeaderInfo__userName, h1');
    if (h) {
      // Берём только текст, без значков вроде «Verified».
      const own = Array.from(h.childNodes).filter((n) => n.nodeType === 3).map((n) => n.textContent).join(' ').trim();
      const t = (own || h.textContent).trim().replace(/\s+/g, ' ').replace(/\s*Verified$/i, '');
      if (t) return t.slice(0, 80);
    }
    return document.title.replace(/ \| .*$/, '').replace(/^Stream /, '');
  }

  // ---------- действия ----------
  function click(sel) {
    const el = typeof sel === 'string' ? $(sel) : sel;
    if (!el) return false;
    el.click();
    return true;
  }

  function mouse(el, type, x, y, target) {
    const opts = { bubbles: true, cancelable: true, composed: true, clientX: x, clientY: y, screenX: x, screenY: y, button: 0, buttons: type.endsWith('up') ? 0 : 1, view: window };
    const t = target || el;
    if (type.startsWith('pointer')) t.dispatchEvent(new PointerEvent(type, { ...opts, pointerId: 1, pointerType: 'mouse', isPrimary: true }));
    else t.dispatchEvent(new MouseEvent(type, opts));
  }

  function seek(frac) {
    const wrap = $('.playbackTimeline__progressWrapper');
    if (!wrap) return;
    frac = Math.max(0, Math.min(0.999, Number(frac) || 0));
    const r = wrap.getBoundingClientRect();
    if (!r.width) return;
    const x = r.left + r.width * frac;
    const y = r.top + r.height / 2;
    mouse(wrap, 'pointerdown', x, y);
    mouse(wrap, 'mousedown', x, y);
    mouse(wrap, 'pointermove', x, y, document);
    mouse(wrap, 'mousemove', x, y, document);
    mouse(wrap, 'pointerup', x, y, document);
    mouse(wrap, 'mouseup', x, y, document);
  }

  function key(code, keyName, shift) {
    const opts = { key: keyName, code: keyName, keyCode: code, which: code, shiftKey: !!shift, bubbles: true, cancelable: true, view: window };
    const t = document.body;
    t.dispatchEvent(new KeyboardEvent('keydown', opts));
    t.dispatchEvent(new KeyboardEvent('keyup', opts));
  }

  function setVolume(v) {
    v = Math.max(0, Math.min(1, Number(v)));
    const slider = $('.volume__sliderWrapper');
    const box = $('.volume');
    if (!slider) return;
    // Раскрываем ползунок, чтобы у него были размеры, и кликаем в нужное место.
    const wasExpanded = box && box.classList.contains('expanded');
    if (box && !wasExpanded) {
      box.classList.add('expanded', 'hover');
      box.dispatchEvent(new MouseEvent('mouseover', { bubbles: true }));
      box.dispatchEvent(new MouseEvent('mouseenter', { bubbles: false }));
    }
    const bg = $('.volume__sliderBackground', slider) || slider;
    const r = bg.getBoundingClientRect();
    if (r.height > 4) {
      const x = r.left + r.width / 2;
      const y = r.bottom - r.height * v;
      mouse(slider, 'mousedown', x, y);
      mouse(slider, 'mousemove', x, y, document);
      mouse(slider, 'mouseup', x, y, document);
    }
    // Запасной путь: горячие клавиши Shift+↑/↓ (шаг 10%).
    setTimeout(() => {
      const now = Number(slider.getAttribute('aria-valuenow'));
      if (!isNaN(now) && Math.abs(now - v) > 0.06) {
        const steps = Math.round((v - now) * 10);
        for (let i = 0; i < Math.abs(steps); i++) key(steps > 0 ? 38 : 40, steps > 0 ? 'ArrowUp' : 'ArrowDown', true);
      }
      if (box && !wasExpanded) {
        box.classList.remove('expanded', 'hover');
        box.dispatchEvent(new MouseEvent('mouseout', { bubbles: true }));
        box.dispatchEvent(new MouseEvent('mouseleave', { bubbles: false }));
      }
      pushState(true);
    }, 60);
  }

  // Переход внутри SoundCloud без перезагрузки страницы (музыка не прерывается).
  function navigate(path) {
    if (typeof path !== 'string' || !path.startsWith('/')) return;
    if (location.pathname + location.search === path) {
      listSoon();
      return;
    }
    const a = document.createElement('a');
    a.href = path;
    a.style.display = 'none';
    (document.querySelector('#content') || document.body).appendChild(a);
    a.click();
    a.remove();
    setTimeout(() => {
      // Если SPA-переход не сработал — обычный переход.
      if (location.pathname + location.search !== path && !location.href.endsWith(path)) location.assign(path);
    }, 1500);
    listSoon();
  }

  function playItem(i, href) {
    let btn = items[i];
    if (!btn || !btn.isConnected) {
      scanList();
      btn = items[i];
    }
    if (href) {
      // Список мог поменяться — ищем по ссылке.
      const idx = items.findIndex((b) => describe(b).href === href);
      if (idx >= 0) btn = items[idx];
    }
    if (btn) {
      btn.click();
      setTimeout(() => sendList(true), 400);
    }
  }

  function handle(msg) {
    switch (msg.cmd) {
      case 'toggle': {
        const btn = $('.playControls__play');
        if (btn && !btn.classList.contains('disabled')) btn.click();
        else if (items.length || scanList().length) playItem(0);
        break;
      }
      case 'play':
        if (!$('.playControls__play.playing')) handle({ cmd: 'toggle' });
        break;
      case 'pause':
        if ($('.playControls__play.playing')) click('.playControls__play');
        break;
      case 'next':
        click('.skipControl__next');
        break;
      case 'prev':
        click('.skipControl__previous');
        break;
      case 'like':
        click('.playbackSoundBadge__like');
        break;
      case 'shuffle':
        click('.shuffleControl');
        break;
      case 'repeat':
        click('.repeatControl');
        break;
      case 'mute':
        click('.volume__button');
        break;
      case 'seek':
        seek(msg.frac);
        break;
      case 'volume':
        setVolume(msg.value);
        break;
      case 'playItem':
        playItem(msg.i, msg.href);
        break;
      case 'search':
        if (msg.q) navigate('/search/sounds?q=' + encodeURIComponent(String(msg.q).trim()));
        break;
      case 'nav':
        navigate(msg.path);
        break;
      case 'openCurrent': {
        const t = $('.playbackSoundBadge__titleLink');
        if (t) navigate(t.getAttribute('href'));
        break;
      }
      case 'more':
        window.scrollTo(0, document.documentElement.scrollHeight);
        listSoon();
        break;
      case 'refresh':
        pushState(true);
        sendList(true);
        break;
    }
    setTimeout(() => pushState(true), 150);
  }

  // ---------- связь с расширением ----------
  let port = null;

  function connectPort() {
    try {
      port = chrome.runtime.connect({ name: 'sc' });
    } catch (_) {
      // Расширение обновили/удалили — старый скрипт больше не нужен.
      port = null;
      return;
    }
    port.onMessage.addListener((msg) => {
      if (msg && msg.type === 'cmd') handle(msg);
    });
    port.onDisconnect.addListener(() => {
      port = null;
      setTimeout(connectPort, 1000);
    });
    lastStateJson = '';
    lastListJson = '';
    pushState(true);
    sendList(true);
  }

  function post(obj) {
    if (!port) return;
    try {
      port.postMessage(obj);
    } catch (_) {
      port = null;
    }
  }

  let lastStateJson = '';
  let lastStateAt = 0;
  function pushState(force) {
    const s = readState();
    const { ts, ...cmp } = s;
    const json = JSON.stringify(cmp);
    const now = Date.now();
    if (!force && json === lastStateJson && now - lastStateAt < 10000) return;
    lastStateJson = json;
    lastStateAt = now;
    post({ type: 'state', state: s });
  }

  let lastListJson = '';
  function sendList(force) {
    const list = { title: pageTitle(), page: location.pathname + location.search, items: scanList() };
    const json = JSON.stringify(list);
    if (!force && json === lastListJson) return;
    lastListJson = json;
    post({ type: 'list', list });
  }

  let listTimers = [];
  function listSoon() {
    listTimers.forEach(clearTimeout);
    listTimers = [600, 1500, 3000, 5000].map((d) => setTimeout(() => sendList(false), d));
  }

  // Изменения в плеере — сразу отправляем (MutationObserver не тормозится в фоновой вкладке).
  let pending = false;
  const observer = new MutationObserver(() => {
    if (pending) return;
    pending = true;
    Promise.resolve().then(() => {
      pending = false;
      pushState(false);
    });
  });
  function observePlayer() {
    const pc = $('.playControls');
    if (pc) observer.observe(pc, { subtree: true, childList: true, attributes: true, characterData: true });
    else setTimeout(observePlayer, 1000);
  }

  // Изменения на странице (подгрузка, переходы) — обновляем список не чаще раза в 1.5 с.
  let listCheckAt = 0;
  let listCheckTimer = null;
  const pageObserver = new MutationObserver(() => {
    const now = Date.now();
    if (now - listCheckAt > 1500) {
      listCheckAt = now;
      sendList(false);
    } else if (!listCheckTimer) {
      listCheckTimer = setTimeout(() => {
        listCheckTimer = null;
        listCheckAt = Date.now();
        sendList(false);
      }, 1500);
    }
  });
  function observePage() {
    const c = $('#content') || document.body;
    pageObserver.observe(c, { subtree: true, childList: true });
  }

  setInterval(() => pushState(false), 1000);

  if (typeof chrome !== 'undefined' && chrome.runtime && chrome.runtime.connect) {
    connectPort();
  }
  observePlayer();
  observePage();

  // Для отладки из консоли.
  window.__scRemote = { readState, scanList, handle };
})();
