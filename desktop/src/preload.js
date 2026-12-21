const { contextBridge, ipcRenderer } = require('electron')

contextBridge.exposeInMainWorld('hush', {
  token: () => ipcRenderer.invoke('auth:token'),
  logged: () => ipcRenderer.invoke('auth:logged'),
  login: () => ipcRenderer.invoke('auth:login'),
  logout: () => ipcRenderer.invoke('auth:logout'),
  minimize: () => ipcRenderer.send('win:min'),
  maximize: () => ipcRenderer.send('win:max'),
  close: () => ipcRenderer.send('win:close'),
  open: (url) => ipcRenderer.send('open', url),
  onMax: (cb) => ipcRenderer.on('win:max', (_e, v) => cb(v)),
})
