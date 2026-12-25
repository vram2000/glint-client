const { contextBridge, ipcRenderer } = require('electron');

const channels = ['game:progress', 'game:status', 'game:log', 'game:state', 'settings:changed', 'update:available', 'update:progress', 'update:none'];

contextBridge.exposeInMainWorld('glint', {
  getSettings: () => ipcRenderer.invoke('settings:get'),
  setSettings: (p) => ipcRenderer.invoke('settings:set', p),
  getVersions: (s) => ipcRenderer.invoke('versions:get', s),
  getMods: () => ipcRenderer.invoke('mods:get'),
  getModInfo: () => ipcRenderer.invoke('mods:info'),
  launch: (v) => ipcRenderer.invoke('game:launch', v),
  testProxy: (h, p) => ipcRenderer.invoke('proxy:test', h, p),
  minimize: () => ipcRenderer.send('win:min'),
  close: () => ipcRenderer.send('win:close'),
  openFolder: () => ipcRenderer.send('folder:open'),
  checkUpdate: () => ipcRenderer.invoke('update:check'),
  installUpdate: () => ipcRenderer.invoke('update:install'),
  on: (ch, fn) => {
    if (!channels.includes(ch)) return;
    ipcRenderer.on(ch, (_e, d) => fn(d));
  }
});
