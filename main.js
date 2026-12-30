const { app, BrowserWindow, ipcMain, shell } = require('electron');
const { spawn } = require('child_process');
const path = require('path');
const fs = require('fs');
const launcher = require('./launcher');

const defaults = {
  accounts: [],
  active: 0,
  background: 0,
  version: '1.21.11',
  snapshots: false,
  ram: 4,
  javaPath: '',
  useMod: true,
  hideInGame: true,
  proxy: { enabled: false, host: '', port: '', user: '', pass: '' }
};

let win;
let settings;
let settingsPath;

function loadSettings() {
  try {
    settings = { ...defaults, ...JSON.parse(fs.readFileSync(settingsPath, 'utf8')) };
    settings.proxy = { ...defaults.proxy, ...settings.proxy };
  } catch (e) {
    settings = JSON.parse(JSON.stringify(defaults));
  }
}

function saveSettings() {
  try { fs.writeFileSync(settingsPath, JSON.stringify(settings, null, 2)); } catch (e) { /* ignore */ }
}

function createWindow() {
  win = new BrowserWindow({
    width: 960,
    height: 600,
    frame: false,
    transparent: true,
    resizable: false,
    backgroundColor: '#00000000',
    title: 'Glint Launcher',
    webPreferences: {
      preload: path.join(__dirname, 'preload.js'),
      contextIsolation: true,
      nodeIntegration: false
    }
  });
  win.loadFile(path.join(__dirname, 'index.html'));
  // F12 - консоль разработчика (для поиска ошибок)
  win.webContents.on('before-input-event', (_e, input) => {
    if (input.type === 'keyDown' && input.key === 'F12') win.webContents.openDevTools({ mode: 'detach' });
  });
}

app.whenReady().then(() => {
  settingsPath = path.join(app.getPath('userData'), 'settings.json');
  loadSettings();
  // новая версия лаунчера: сбрасываем кэш модов, чтобы не остался старый мод поверх вшитого
  if (settings.lastVer !== app.getVersion()) {
    try { fs.rmSync(launcher.cacheDir(), { recursive: true, force: true }); } catch (e) { /* нет кэша */ }
    settings.lastVer = app.getVersion();
    saveSettings();
  }
  createWindow();
});

app.on('window-all-closed', () => app.quit());

// ---------- автообновление лаунчера ----------
let pendingUpdate = null;

function verNum(v) {
  const m = /(\d+)\.(\d+)\.(\d+)/.exec(String(v));
  return m ? [Number(m[1]), Number(m[2]), Number(m[3])] : [0, 0, 0];
}

function isNewer(a, b) {
  for (let i = 0; i < 3; i++) {
    if (a[i] !== b[i]) return a[i] > b[i];
  }
  return false;
}

async function checkUpdate(manual) {
  try {
    const rel = await launcher.latestRelease();
    const asset = rel && (rel.assets || []).find((a) => /GlintLauncher.*\.exe$/i.test(a.name));
    if (rel && asset && isNewer(verNum(rel.tag_name), verNum(app.getVersion()))) {
      pendingUpdate = { tag: rel.tag_name, url: asset.browser_download_url, page: rel.html_url };
      if (win && !win.isDestroyed()) win.webContents.send('update:available', { version: rel.tag_name });
    } else if (manual && win && !win.isDestroyed()) {
      win.webContents.send('update:none', {});
    }
  } catch (e) {
    if (manual && win && !win.isDestroyed()) win.webContents.send('update:none', {});
  }
}

async function installUpdate() {
  if (!pendingUpdate) return;
  const target = process.env.PORTABLE_EXECUTABLE_FILE;
  if (!target) {
    shell.openExternal(pendingUpdate.page || pendingUpdate.url);
    return;
  }
  try {
    const tmp = path.join(app.getPath('temp'), 'GlintLauncher-new.exe');
    const r = await fetch(pendingUpdate.url, { headers: { 'User-Agent': 'GlintLauncher' } });
    if (!r.ok) throw new Error('HTTP ' + r.status);
    const total = Number(r.headers.get('content-length')) || 0;
    const chunks = [];
    let got = 0;
    const reader = r.body.getReader();
    for (;;) {
      const { done, value } = await reader.read();
      if (done) break;
      chunks.push(Buffer.from(value));
      got += value.length;
      if (total && win && !win.isDestroyed()) win.webContents.send('update:progress', { percent: (got / total) * 100 });
    }
    fs.writeFileSync(tmp, Buffer.concat(chunks));
    const bat = path.join(app.getPath('temp'), 'glint-update.bat');
    fs.writeFileSync(bat, [
      '@echo off',
      'timeout /t 2 /nobreak >nul',
      ':retry',
      'copy /y "' + tmp + '" "' + target + '" >nul 2>&1',
      'if errorlevel 1 (',
      '  timeout /t 1 /nobreak >nul',
      '  goto retry',
      ')',
      'start "" "' + target + '"',
      'del "' + tmp + '" >nul 2>&1',
      '(goto) 2>nul & del "%~f0"'
    ].join('\r\n'));
    spawn('cmd.exe', ['/c', bat], { detached: true, stdio: 'ignore', windowsHide: true }).unref();
    app.quit();
  } catch (e) {
    if (win && !win.isDestroyed()) win.webContents.send('game:status', { text: 'Не удалось обновить лаунчер: ' + e.message });
  }
}

ipcMain.handle('update:check', () => checkUpdate(true));
ipcMain.handle('update:install', () => installUpdate());

const resourcesDir = () => (app.isPackaged ? path.join(process.resourcesPath, 'resources') : path.join(__dirname, 'resources'));

ipcMain.handle('settings:get', () => settings);

ipcMain.handle('settings:set', (_e, patch) => {
  settings = { ...settings, ...patch };
  if (patch && patch.proxy) settings.proxy = { ...defaults.proxy, ...patch.proxy };
  saveSettings();
  return settings;
});

ipcMain.handle('versions:get', (_e, snaps) => launcher.getVersions(!!snaps));

ipcMain.handle('mods:get', () => launcher.modBadges(resourcesDir()));

ipcMain.handle('mods:info', () => launcher.modVersions(resourcesDir()));

ipcMain.handle('proxy:test', (_e, host, port) => launcher.testProxy(host, Number(port)));

let lastVersion = null;

function restartFile() {
  return path.join(process.env.APPDATA || app.getPath('home'), '.minecraft', 'glint', 'restart.json');
}

// Мод просит перезапустить игру с другим ником (смена аккаунта прямо в игре)
function checkRestart() {
  try {
    const f = restartFile();
    if (!fs.existsSync(f)) return;
    const req = JSON.parse(fs.readFileSync(f, 'utf8'));
    fs.unlinkSync(f);
    if (!req.nick || !/^[A-Za-z0-9_]{3,16}$/.test(req.nick) || !lastVersion) return;
    let idx = settings.accounts.findIndex((a) => a.nick === req.nick);
    if (idx < 0) {
      settings.accounts.push({ nick: req.nick });
      idx = settings.accounts.length - 1;
    }
    settings.active = idx;
    saveSettings();
    if (win && !win.isDestroyed()) {
      win.webContents.send('settings:changed', {});
      win.webContents.send('game:status', { text: 'Перезапуск игры с ником ' + req.nick + '…' });
    }
    startGame(lastVersion).then((res) => {
      if (!res.ok && win && !win.isDestroyed()) win.webContents.send('game:status', { text: 'Ошибка перезапуска: ' + res.error });
    });
  } catch (e) { /* игнорируем */ }
}

async function startGame(versionId) {
  lastVersion = versionId;
  const send = (ch, data) => {
    if (!win || win.isDestroyed()) return;
    if (ch === 'game:state') {
      if (data.state === 'ingame' && settings.hideInGame) win.hide();
      if (data.state === 'closed') {
        win.show();
        win.focus();
        setTimeout(checkRestart, 600);
      }
    }
    win.webContents.send(ch, data);
  };
  try {
    await launcher.launch(settings, versionId, send, resourcesDir());
    send('game:status', { state: 'running', text: 'Игра запущена' });
    return { ok: true };
  } catch (err) {
    return { ok: false, error: String((err && err.message) || err) };
  }
}

ipcMain.handle('game:launch', (_e, versionId) => startGame(versionId));

ipcMain.on('win:min', () => win && win.minimize());
ipcMain.on('win:close', () => app.quit());
ipcMain.on('folder:open', () => {
  const dir = path.join(process.env.APPDATA || app.getPath('home'), '.minecraft', 'glint');
  fs.mkdirSync(dir, { recursive: true });
  shell.openPath(dir);
});
