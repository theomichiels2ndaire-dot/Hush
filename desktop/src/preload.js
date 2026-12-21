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
  eqStatus: () => ipcRenderer.invoke('eq:status'),
  eqWrite: (t) => ipcRenderer.invoke('eq:write', t),
  eqModels: () => ipcRenderer.invoke('eq:models'),
  onMax: (cb) => ipcRenderer.on('win:max', (_e, v) => cb(v)),
  // mini-lecteur : la fenêtre principale lui envoie l'état et reçoit ses ordres
  openMini: () => ipcRenderer.send('mini:open'),
  miniState: (s) => ipcRenderer.send('mini:state', s),
  onMiniCmd: (cb) => ipcRenderer.on('mini:cmd', (_e, c) => cb(c)),
  // côté mini-lecteur
  miniCmd: (c) => ipcRenderer.send('mini:cmd', c),
  onMiniState: (cb) => ipcRenderer.on('mini:state', (_e, s) => cb(s)),
})
