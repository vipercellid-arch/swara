const { app, BrowserWindow, shell } = require('electron');

const NOTCH_INJECT_JS = `
(() => {
  if (document.getElementById('swara-win-notch')) return;
  const style = document.createElement('style');
  style.textContent = \`
    #swara-win-notch {
      position: fixed; top: 0; left: 50%; transform: translateX(-50%);
      z-index: 999999; background: rgba(7, 8, 12, 0.96);
      border: 1px solid rgba(255,255,255,0.14); border-top: none;
      border-radius: 0 0 20px 20px; padding: 6px 16px; color: #fff;
      font-family: system-ui, -apple-system, sans-serif;
      display: none; align-items: center; gap: 10px;
      box-shadow: 0 10px 30px rgba(0,0,0,0.55); cursor: pointer;
      transition: all 0.28s cubic-bezier(0.22, 1, 0.36, 1);
      min-width: 210px; max-width: 340px;
    }
    #swara-win-notch.active { display: flex; }
    #swara-win-notch img { width: 24px; height: 24px; border-radius: 50%; object-fit: cover; }
    #swara-win-notch .sw-meta { flex: 1; overflow: hidden; }
    #swara-win-notch .sw-title { font-size: 12px; font-weight: 700; white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    #swara-win-notch .sw-sub { font-size: 10px; color: rgba(255,255,255,0.65); white-space: nowrap; overflow: hidden; text-overflow: ellipsis; }
    #swara-win-notch .sw-dot { width: 8px; height: 8px; border-radius: 50%; background: #4ADE80; flex-shrink: 0; }
    #swara-win-notch .sw-btns { display: none; gap: 10px; margin-left: 6px; }
    #swara-win-notch.expanded { padding: 10px 18px; border-radius: 0 0 24px 24px; min-width: 320px; }
    #swara-win-notch.expanded .sw-btns { display: flex; }
    #swara-win-notch button { background: rgba(255,255,255,0.12); border: none; color: #fff; border-radius: 50%; width: 26px; height: 26px; cursor: pointer; font-size: 11px; }
  \`;
  document.head.appendChild(style);
  const el = document.createElement('div');
  el.id = 'swara-win-notch';
  el.innerHTML = '<img class="sw-art" /><div class="sw-meta"><div class="sw-title"></div><div class="sw-sub"></div></div><div class="sw-btns"><button data-act="prev">⏮</button><button data-act="play">⏯</button><button data-act="next">⏭</button></div><div class="sw-dot"></div>';
  el.addEventListener('click', (e) => {
    const act = e.target?.dataset?.act;
    if (act === 'prev') { document.querySelector('.previous-button')?.click(); return; }
    if (act === 'play') { document.querySelector('#play-pause-button')?.click(); return; }
    if (act === 'next') { document.querySelector('.next-button')?.click(); return; }
    el.classList.toggle('expanded');
  });
  document.body.appendChild(el);
  setInterval(() => {
    const playBtn = document.querySelector('#play-pause-button');
    const isPlaying = playBtn && /pause|jeda/i.test(playBtn.getAttribute('aria-label') || playBtn.title || '');
    const titleEl = document.querySelector('ytmusic-player-bar .title');
    const subEl = document.querySelector('ytmusic-player-bar .byline');
    const imgEl = document.querySelector('ytmusic-player-bar img.image');
    if (isPlaying && titleEl && titleEl.textContent.trim()) {
      el.classList.add('active');
      el.querySelector('.sw-title').textContent = titleEl.textContent.trim();
      el.querySelector('.sw-sub').textContent = subEl ? subEl.textContent.trim() : 'Swara';
      if (imgEl && imgEl.src) el.querySelector('.sw-art').src = imgEl.src;
    } else {
      el.classList.remove('active');
    }
  }, 800);
})();
`;

function createWindow() {
  const win = new BrowserWindow({
    width: 1180,
    height: 760,
    minWidth: 900,
    minHeight: 620,
    title: 'Swara',
    backgroundColor: '#07080a',
    autoHideMenuBar: true,
    webPreferences: {
      nodeIntegration: false,
      contextIsolation: true,
    },
  });

  win.loadURL('https://music.youtube.com');
  win.webContents.on('did-finish-load', () => {
    win.webContents.executeJavaScript(NOTCH_INJECT_JS).catch(() => {});
  });
  win.webContents.setWindowOpenHandler(({ url }) => {
    shell.openExternal(url);
    return { action: 'deny' };
  });
}

app.whenReady().then(() => {
  createWindow();
  app.on('activate', () => {
    if (BrowserWindow.getAllWindows().length === 0) createWindow();
  });
});

app.on('window-all-closed', () => {
  if (process.platform !== 'darwin') app.quit();
});
