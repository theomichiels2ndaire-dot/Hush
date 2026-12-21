// Hush PC — processus principal : la fenêtre, la connexion à Spotify et le stockage des jetons.
const { app, BrowserWindow, ipcMain, shell, safeStorage } = require('electron')
const path = require('path')
const fs = require('fs')
const http = require('http')
const crypto = require('crypto')

const REDIRECT = 'http://127.0.0.1:8888/callback'
const SCOPES = 'user-read-private user-library-read user-library-modify playlist-read-private playlist-read-collaborative user-read-playback-state user-modify-playback-state user-read-currently-playing'
// sans ces droits, Spotify ne donne pas tes playlists privées : on redemande une connexion
const NEEDED = ['playlist-read-private']

function clientId() {
  try { return JSON.parse(fs.readFileSync(path.join(__dirname, '..', 'config.json'), 'utf8')).clientId || '' } catch { return '' }
}

// ---------------------------------------------------------------- jetons (chiffrés par Windows)

const authFile = () => path.join(app.getPath('userData'), 'auth.bin')
let auth = null // { access, refresh, expires }

function loadAuth() {
  try {
    const raw = fs.readFileSync(authFile())
    const txt = safeStorage.isEncryptionAvailable() ? safeStorage.decryptString(raw) : raw.toString('utf8')
    auth = JSON.parse(txt)
  } catch { auth = null }
}

function saveAuth() {
  try {
    const txt = JSON.stringify(auth)
    fs.writeFileSync(authFile(), safeStorage.isEncryptionAvailable() ? safeStorage.encryptString(txt) : Buffer.from(txt))
  } catch {}
}

async function tokenCall(params) {
  const res = await fetch('https://accounts.spotify.com/api/token', {
    method: 'POST',
    headers: { 'Content-Type': 'application/x-www-form-urlencoded' },
    body: new URLSearchParams({ client_id: clientId(), ...params }).toString(),
  })
  const j = await res.json().catch(() => ({}))
  if (!res.ok || !j.access_token) throw new Error(j.error_description || j.error || 'Spotify a refusé la connexion')
  auth = {
    access: j.access_token,
    refresh: j.refresh_token || (auth && auth.refresh),
    expires: Date.now() + (j.expires_in || 3600) * 1000 - 60_000,
    scope: j.scope || (auth && auth.scope) || '',
  }
  saveAuth()
  return auth.access
}

let refreshing = null
async function accessToken() {
  if (!auth) return null
  if (Date.now() < auth.expires) return auth.access
  if (!auth.refresh) return null
  if (!refreshing) refreshing = tokenCall({ grant_type: 'refresh_token', refresh_token: auth.refresh }).finally(() => { refreshing = null })
  try { return await refreshing } catch { return null }
}

// ---------------------------------------------------------------- connexion (PKCE, comme sur le téléphone)

const b64url = (buf) => buf.toString('base64').replace(/\+/g, '-').replace(/\//g, '_').replace(/=+$/, '')
let server = null

function login() {
  return new Promise((resolve) => {
    if (!clientId()) return resolve({ ok: false, error: 'Identifiant Spotify manquant dans cette version' })
    const verifier = b64url(crypto.randomBytes(48))
    const challenge = b64url(crypto.createHash('sha256').update(verifier).digest())
    const state = b64url(crypto.randomBytes(12))
    try { server && server.close() } catch {}
    server = http.createServer(async (req, res) => {
      const u = new URL(req.url, 'http://127.0.0.1:8888')
      if (u.pathname !== '/callback') { res.writeHead(404); return res.end() }
      const page = (msg) => {
        res.writeHead(200, { 'Content-Type': 'text/html; charset=utf-8' })
        res.end(`<!doctype html><meta charset="utf-8"><body style="background:#000;color:#fff;font:600 20px system-ui;display:grid;place-items:center;height:100vh;margin:0">${msg}</body>`)
      }
      const code = u.searchParams.get('code')
      if (!code || u.searchParams.get('state') !== state) {
        page('Connexion annulée. Tu peux fermer cet onglet.')
        resolve({ ok: false, error: u.searchParams.get('error') || 'Connexion annulée' })
      } else {
        try {
          await tokenCall({ grant_type: 'authorization_code', code, redirect_uri: REDIRECT, code_verifier: verifier })
          page('C’est bon, retourne dans Hush. Tu peux fermer cet onglet.')
          resolve({ ok: true })
          if (win) { if (win.isMinimized()) win.restore(); win.focus() }
        } catch (e) {
          page('Spotify a refusé la connexion.')
          resolve({ ok: false, error: String(e.message || e) })
        }
      }
      setTimeout(() => { try { server.close() } catch {} }, 500)
    })
    server.on('error', () => resolve({ ok: false, error: 'Le port 8888 est déjà pris par une autre appli' }))
    server.listen(8888, '127.0.0.1', () => {
      const url = 'https://accounts.spotify.com/authorize?' + new URLSearchParams({
        response_type: 'code', client_id: clientId(), redirect_uri: REDIRECT, scope: SCOPES,
        code_challenge_method: 'S256', code_challenge: challenge, state,
      })
      shell.openExternal(url)
    })
  })
}

// ---------------------------------------------------------------- fenêtre

let win = null

function createWindow() {
  win = new BrowserWindow({
    width: 1180, height: 760, minWidth: 820, minHeight: 560,
    frame: false, backgroundColor: '#000000', show: false,
    icon: path.join(__dirname, 'icon.png'),
    title: 'Hush',
    // backgroundThrottling coupé : le mini-lecteur reste à jour même fenêtre réduite
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false, sandbox: true, backgroundThrottling: false },
  })
  win.loadFile(path.join(__dirname, 'index.html'))
  win.on('closed', () => { win = null; if (mini) mini.close() })
  win.once('ready-to-show', () => win.show())
  win.on('maximize', () => win.webContents.send('win:max', true))
  win.on('unmaximize', () => win.webContents.send('win:max', false))
  // liens externes dans le navigateur
  win.webContents.setWindowOpenHandler(({ url }) => { shell.openExternal(url); return { action: 'deny' } })
}

// ---------------------------------------------------------------- mini-lecteur flottant (toujours au-dessus)

let mini = null
const { screen } = require('electron')

function openMini() {
  if (mini) { mini.show(); mini.focus(); return }
  const wa = screen.getPrimaryDisplay().workArea
  const W = 380, Hh = 104
  mini = new BrowserWindow({
    width: W, height: Hh, x: wa.x + wa.width - W - 24, y: wa.y + wa.height - Hh - 24,
    frame: false, resizable: false, maximizable: false, minimizable: false, fullscreenable: false,
    transparent: true, backgroundColor: '#00000000', hasShadow: true, skipTaskbar: true, alwaysOnTop: true, show: false,
    icon: path.join(__dirname, 'icon.png'), title: 'Hush mini',
    webPreferences: { preload: path.join(__dirname, 'preload.js'), contextIsolation: true, nodeIntegration: false, sandbox: true },
  })
  mini.setAlwaysOnTop(true, 'floating')
  mini.loadFile(path.join(__dirname, 'mini.html'))
  mini.once('ready-to-show', () => { mini.showInactive(); if (win) win.webContents.send('mini:cmd', 'hello') })
  mini.on('closed', () => { mini = null })
}

ipcMain.on('mini:open', () => { openMini(); if (win) win.minimize() })
ipcMain.on('mini:state', (_e, s) => { if (mini) mini.webContents.send('mini:state', s) })
ipcMain.on('mini:cmd', (_e, c) => {
  if (c === 'expand') { if (win) { win.restore(); win.show(); win.focus() } if (mini) mini.close(); return }
  if (c === 'close') { if (mini) mini.close(); return }
  if (win) win.webContents.send('mini:cmd', c)
})

ipcMain.handle('auth:token', () => accessToken())
ipcMain.handle('auth:logged', () => {
  if (!(auth && (auth.refresh || auth.access))) return false
  if (!NEEDED.every((s) => (auth.scope || '').split(' ').includes(s))) return 'rescope'
  return true
})

// ---------------------------------------------------------------- égaliseur : Equalizer APO (gratuit) applique la courbe à tout le son du PC

const APO_DIR = path.join(process.env.ProgramW6432 || process.env.ProgramFiles || 'C:\\Program Files', 'EqualizerAPO', 'config')
ipcMain.handle('eq:models', () => { try { return fs.readFileSync(path.join(__dirname, 'autoeq.tsv'), 'utf8') } catch { return '' } })
ipcMain.handle('eq:status', () => ({ installed: fs.existsSync(path.join(APO_DIR, 'config.txt')) }))
ipcMain.handle('eq:write', (_e, text) => {
  try {
    if (!fs.existsSync(path.join(APO_DIR, 'config.txt'))) return { ok: false, error: 'Equalizer APO n’est pas installé' }
    fs.writeFileSync(path.join(APO_DIR, 'hush.txt'), text, 'utf8')
    // config.txt d'Equalizer APO inclut notre fichier (une seule fois)
    const cfgPath = path.join(APO_DIR, 'config.txt')
    const cfg = fs.readFileSync(cfgPath, 'utf8')
    if (!/^\s*Include:\s*hush\.txt\s*$/mi.test(cfg)) fs.writeFileSync(cfgPath, cfg.replace(/\s*$/, '') + '\r\nInclude: hush.txt\r\n', 'utf8')
    return { ok: true }
  } catch (e) {
    return { ok: false, error: e.code === 'EPERM' || e.code === 'EACCES' ? 'Windows refuse l’écriture dans le dossier d’Equalizer APO' : String(e.message || e) }
  }
})
ipcMain.handle('auth:login', () => login())
ipcMain.handle('auth:logout', () => { auth = null; try { fs.unlinkSync(authFile()) } catch {}; return true })
ipcMain.on('win:min', () => win && win.minimize())
ipcMain.on('win:max', () => win && (win.isMaximized() ? win.unmaximize() : win.maximize()))
ipcMain.on('win:close', () => win && win.close())
ipcMain.on('open', (_e, url) => { if (/^https:\/\/(open\.spotify\.com|sourceforge\.net\/projects\/equalizerapo)\//.test(url)) shell.openExternal(url) })

if (!app.requestSingleInstanceLock()) {
  app.quit()
} else {
  app.on('second-instance', () => { if (win) { if (win.isMinimized()) win.restore(); win.focus() } })
  app.whenReady().then(() => {
    loadAuth()
    createWindow()
  })
  app.on('window-all-closed', () => app.quit())
}
