const { app, BrowserWindow, globalShortcut, shell, nativeTheme } = require('electron');

const SWARA_DESKTOP_INJECT_JS = `
(() => {
  if (document.getElementById('swara-desk-notch')) return;
  const style = document.createElement('style');
  style.textContent = \`
    html, body, ytmusic-app, ytmusic-app-layout {
      background-color: #070709 !important;
      scrollbar-width: thin;
      scrollbar-color: rgba(255,255,255,0.18) transparent;
    }
    #swara-desk-notch {
      position: fixed; top: 10px; left: 50%; transform: translateX(-50%);
      z-index: 999999; background: rgba(12, 12, 16, 0.86);
      backdrop-filter: blur(26px) saturate(175%); -webkit-backdrop-filter: blur(26px) saturate(175%);
      border: 1px solid rgba(255,255,255,0.14);
      border-radius: 999px; padding: 6px 14px; color: #fff;
      font-family: -apple-system, BlinkMacSystemFont, 'Inter', 'Segoe UI', sans-serif;
      display: none; align-items: center; gap: 10px;
      box-shadow: 0 14px 38px rgba(0,0,0,0.52); cursor: default;
      transition: all 0.28s cubic-bezier(0.22, 1, 0.36, 1);
      min-width: 260px; max-width: 460px;
    }
    #swara-desk-notch.light {
      background: rgba(255, 255, 255, 0.92);
      border: 1px solid rgba(0,0,0,0.10);
      color: #111114;
      box-shadow: 0 12px 30px rgba(0,0,0,0.14);
    }
    #swara-desk-notch.active { display: flex; }
    #swara-desk-notch img { width: 28px; height: 28px; border-radius: 8px; object-fit: cover; flex-shrink: 0; }
    #swara-desk-notch .sw-meta { flex: 1; overflow: hidden; }
    #swara-desk-notch .sw-title { font-size: 12.5px; font-weight: 700; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    #swara-desk-notch .sw-sub { font-size: 10.5px; opacity: 0.65; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    #swara-desk-notch .sw-dot { width: 7px; height: 7px; border-radius: 50%; background: #22C55E; flex-shrink: 0; }
    #swara-desk-notch .sw-btns { display: flex; gap: 6px; margin-left: 4px; }
    #swara-desk-notch button {
      background: rgba(128,128,140,0.18); border: none; color: inherit;
      border-radius: 50%; width: 28px; height: 28px; cursor: pointer;
      font-size: 11px; display: grid; place-items: center;
      transition: transform 0.14s ease, background 0.16s ease;
    }
    #swara-desk-notch button:hover { background: rgba(128,128,140,0.34); transform: scale(1.06); }
    #swara-desk-notch button:active { transform: scale(0.92); }
    ytmusic-mealbar-promo-renderer, tp-yt-paper-dialog.ytmusic-popup-container, .ytmusic-nav-bar .upgrade-button { display: none !important; }
  \`;
  document.head.appendChild(style);

  const el = document.createElement('div');
  el.id = 'swara-desk-notch';
  el.innerHTML =
    '<img class="sw-art" />' +
    '<div class="sw-meta"><div class="sw-title">Swara Desktop</div><div class="sw-sub">Siap diputar</div></div>' +
    '<div class="sw-btns">' +
      '<button data-act="prev" title="Sebelumnya">⏮</button>' +
      '<button data-act="play" title="Putar/Jeda">⏯</button>' +
      '<button data-act="next" title="Berikutnya">⏭</button>' +
      '<button data-act="lyrics" title="Buka Lirik">❝</button>' +
      '<button data-act="theme" title="Tema Terang/Gelap">◐</button>' +
    '</div>' +
    '<div class="sw-dot"></div>';

  el.addEventListener('click', (e) => {
    const act = e.target && e.target.dataset ? e.target.dataset.act : '';
    if (act === 'prev') { document.querySelector('.previous-button')?.click(); return; }
    if (act === 'play') { document.querySelector('#play-pause-button')?.click(); return; }
    if (act === 'next') { document.querySelector('.next-button')?.click(); return; }
    if (act === 'lyrics') {
      const tabs = Array.from(document.querySelectorAll('tp-yt-paper-tab'));
      const lyricTab = tabs.find(t => /lyric|lirik/i.test(t.textContent || ''));
      if (lyricTab) lyricTab.click();
      else document.querySelector('ytmusic-player-bar .toggle-player-page-button')?.click();
      return;
    }
    if (act === 'theme') { el.classList.toggle('light'); return; }
  });
  document.body.appendChild(el);

  setInterval(() => {
    const titleEl = document.querySelector('ytmusic-player-bar .title');
    const subEl = document.querySelector('ytmusic-player-bar .byline');
    const imgEl = document.querySelector('ytmusic-player-bar img.image');
    const title = titleEl ? titleEl.textContent.trim() : '';
    if (title) {
      el.classList.add('active');
      el.querySelector('.sw-title').textContent = title;
      el.querySelector('.sw-sub').textContent = subEl ? subEl.textContent.trim() : 'Swara';
      if (imgEl && imgEl.src) el.querySelector('.sw-art').src = imgEl.src;
    } else {
      el.classList.remove('active');
    }
  }, 800);
})();
`;

let mainWin = null;

function createWindow() {
  const isMac = process.platform === 'darwin';
  mainWin = new BrowserWindow({
    width: 1280,
    height: 820,
    minWidth: 920,
    minHeight: 620,
    title: 'Swara Desktop v2.1.13',
    backgroundColor: nativeTheme.shouldUseDarkColors ? '#070709' : '#fafafc',
    titleBarStyle: isMac ? 'hiddenInset' : 'default',
    autoHideMenuBar: true,
    webPreferences: {
      nodeIntegration: false,
      contextIsolation: true,
    },
  });

  mainWin.loadURL('https://music.youtube.com');
  const inject = () => {
    if (mainWin && !mainWin.isDestroyed()) {
      mainWin.webContents.executeJavaScript(SWARA_DESKTOP_INJECT_JS).catch(() => {});
    }
  };
  mainWin.webContents.on('did-finish-load', inject);
  mainWin.webContents.on('did-navigate-in-page', inject);

  mainWin.webContents.setWindowOpenHandler(({ url }) => {
    if (url.startsWith('https://accounts.google.com') || url.startsWith('https://music.youtube.com')) {
      return { action: 'allow' };
    }
    shell.openExternal(url);
    return { action: 'deny' };
  });
}

app.whenReady().then(() => {
  createWindow();
  globalShortcut.register('MediaPlayPause', () => {
    mainWin?.webContents.executeJavaScript("document.querySelector('#play-pause-button')?.click()").catch(() => {});
  });
  globalShortcut.register('MediaNextTrack', () => {
    mainWin?.webContents.executeJavaScript("document.querySelector('.next-button')?.click()").catch(() => {});
  });
  globalShortcut.register('MediaPreviousTrack', () => {
    mainWin?.webContents.executeJavaScript("document.querySelector('.previous-button')?.click()").catch(() => {});
  });
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('will-quit', () => {
  globalShortcut.unregisterAll();
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
