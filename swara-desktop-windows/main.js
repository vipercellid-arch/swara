const { app, BrowserWindow, globalShortcut, shell, nativeTheme } = require('electron');

const SWARA_DESKTOP_INJECT_JS = `
(() => {
  if (document.getElementById('swara-desk-notch')) return;
  const style = document.createElement('style');
  style.textContent = \`
    #swara-desk-notch {
      position: fixed; top: 8px; left: 50%; transform: translateX(-50%);
      z-index: 999999; background: rgba(12, 12, 16, 0.88);
      backdrop-filter: blur(22px) saturate(160%); -webkit-backdrop-filter: blur(22px) saturate(160%);
      border: 1px solid rgba(255,255,255,0.14);
      border-radius: 999px; padding: 6px 14px; color: #fff;
      font-family: -apple-system, BlinkMacSystemFont, 'Inter', 'Segoe UI', sans-serif;
      display: none; align-items: center; gap: 10px;
      box-shadow: 0 12px 34px rgba(0,0,0,0.45); cursor: pointer;
      transition: all 0.26s cubic-bezier(0.22, 1, 0.36, 1);
      min-width: 230px; max-width: 420px;
    }
    #swara-desk-notch.light {
      background: rgba(255, 255, 255, 0.90);
      border: 1px solid rgba(0,0,0,0.10);
      color: #111114;
      box-shadow: 0 12px 30px rgba(0,0,0,0.12);
    }
    #swara-desk-notch.active { display: flex; }
    #swara-desk-notch img { width: 26px; height: 26px; border-radius: 50%; object-fit: cover; }
    #swara-desk-notch .sw-meta { flex: 1; overflow: hidden; }
    #swara-desk-notch .sw-title { font-size: 12.5px; font-weight: 700; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    #swara-desk-notch .sw-sub { font-size: 10.5px; opacity: 0.65; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    #swara-desk-notch .sw-dot { width: 8px; height: 8px; border-radius: 50%; background: #22C55E; flex-shrink: 0; }
    #swara-desk-notch .sw-btns { display: flex; gap: 6px; margin-left: 4px; }
    #swara-desk-notch button {
      background: rgba(128,128,140,0.18); border: none; color: inherit;
      border-radius: 50%; width: 26px; height: 26px; cursor: pointer;
      font-size: 11px; display: grid; place-items: center;
    }
    #swara-desk-notch button:hover { background: rgba(128,128,140,0.34); }
    ytmusic-mealbar-promo-renderer, tp-yt-paper-dialog.ytmusic-popup-container { display: none !important; }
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
      '<button data-act="theme" title="Tema Terang/Gelap">◐</button>' +
    '</div>' +
    '<div class="sw-dot"></div>';

  el.addEventListener('click', (e) => {
    const act = e.target && e.target.dataset ? e.target.dataset.act : '';
    if (act === 'prev') { document.querySelector('.previous-button')?.click(); return; }
    if (act === 'play') { document.querySelector('#play-pause-button')?.click(); return; }
    if (act === 'next') { document.querySelector('.next-button')?.click(); return; }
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
  }, 900);
})();
`;

let mainWin = null;

function createWindow() {
  const isMac = process.platform === 'darwin';
  mainWin = new BrowserWindow({
    width: 1240,
    height: 800,
    minWidth: 920,
    minHeight: 620,
    title: 'Swara',
    backgroundColor: nativeTheme.shouldUseDarkColors ? '#07080a' : '#fafafc',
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
  // Register global media shortcuts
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
