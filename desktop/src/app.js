// Hush PC — l'interface : lecteur, file d'attente et appareils, via l'API officielle de Spotify.
'use strict'

const $ = (id) => document.getElementById(id)
const H = window.hush || {
  // aperçu dans un navigateur (pas dans l'appli) : rien n'est branché
  token: async () => null, logged: async () => false, login: async () => ({ ok: false }), logout: async () => true,
  minimize() {}, maximize() {}, close() {}, open() {}, onMax() {}, openMini() {}, miniState() {}, onMiniCmd() {}, eqStatus: async () => ({ installed: false }), eqWrite: async () => ({ ok: false }), eqModels: async () => '',
}

// ---------------------------------------------------------------- icônes
const I = {
  play: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M8 5.6v12.8c0 .8.9 1.3 1.6.9l10.2-6.4a1 1 0 0 0 0-1.8L9.6 4.7C8.9 4.3 8 4.8 8 5.6z"/></svg>',
  pause: '<svg viewBox="0 0 24 24" fill="currentColor"><rect x="6" y="4.5" width="4.2" height="15" rx="1.4"/><rect x="13.8" y="4.5" width="4.2" height="15" rx="1.4"/></svg>',
  prev: '<svg viewBox="0 0 24 24" fill="currentColor"><rect x="4.5" y="5" width="2.6" height="14" rx="1.1"/><path d="M19.5 6.3v11.4c0 .8-.9 1.3-1.6.8l-8.6-5.7a1 1 0 0 1 0-1.6l8.6-5.7c.7-.5 1.6 0 1.6.8z"/></svg>',
  next: '<svg viewBox="0 0 24 24" fill="currentColor"><rect x="16.9" y="5" width="2.6" height="14" rx="1.1"/><path d="M4.5 6.3v11.4c0 .8.9 1.3 1.6.8l8.6-5.7a1 1 0 0 0 0-1.6L6.1 5.5c-.7-.5-1.6 0-1.6.8z"/></svg>',
  shuffle: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M16 4h4v4M4 20 20 4M20 16v4h-4M15 15l5 5M4 4l5 5"/></svg>',
  repeat: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M17 2l3 3-3 3"/><path d="M4 11V9a4 4 0 0 1 4-4h12"/><path d="M7 22l-3-3 3-3"/><path d="M20 13v2a4 4 0 0 1-4 4H4"/></svg>',
  repeat1: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M17 2l3 3-3 3"/><path d="M4 11V9a4 4 0 0 1 4-4h12"/><path d="M7 22l-3-3 3-3"/><path d="M20 13v2a4 4 0 0 1-4 4H4"/><path d="M11 10h1.2v5" stroke-width="1.8"/></svg>',
  heart: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M12 20.6 4.6 13.4A4.9 4.9 0 0 1 11.5 6.5l.5.5.5-.5a4.9 4.9 0 0 1 6.9 6.9z"/></svg>',
  heartO: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linejoin="round"><path d="M12 20.6 4.6 13.4A4.9 4.9 0 0 1 11.5 6.5l.5.5.5-.5a4.9 4.9 0 0 1 6.9 6.9z"/></svg>',
  vol: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><path d="M11 5 6 9H3v6h3l5 4z" fill="currentColor"/><path d="M15.5 8.5a5 5 0 0 1 0 7M18.5 5.5a9 9 0 0 1 0 13"/></svg>',
  computer: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="3" y="4" width="18" height="12" rx="2"/><path d="M8 20h8M12 16v4"/></svg>',
  phone: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="7" y="2.5" width="10" height="19" rx="2.5"/><path d="M11 18h2"/></svg>',
  speaker: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round"><rect x="5" y="2.5" width="14" height="19" rx="2.5"/><circle cx="12" cy="14" r="3.5"/><path d="M12 7h.01"/></svg>',
  note: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.6" stroke-linecap="round" stroke-linejoin="round"><path d="M9 18V5l12-2v13"/><circle cx="6" cy="18" r="3"/><circle cx="18" cy="16" r="3"/></svg>',
  min: '<svg viewBox="0 0 14 14" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"><path d="M3 7h8"/></svg>',
  max: '<svg viewBox="0 0 14 14" fill="none" stroke="currentColor" stroke-width="1.5"><rect x="3" y="3" width="8" height="8" rx="1.8"/></svg>',
  unmax: '<svg viewBox="0 0 14 14" fill="none" stroke="currentColor" stroke-width="1.4"><rect x="2.5" y="4.5" width="7" height="7" rx="1.5"/><path d="M5 2.5h5a1.5 1.5 0 0 1 1.5 1.5v5"/></svg>',
  close: '<svg viewBox="0 0 14 14" stroke="currentColor" stroke-width="1.6" stroke-linecap="round"><path d="M3.5 3.5l7 7M10.5 3.5l-7 7"/></svg>',
  pip: '<svg viewBox="0 0 14 14" fill="none" stroke="currentColor" stroke-width="1.4"><rect x="1.5" y="2.5" width="11" height="9" rx="1.8"/><rect x="6.5" y="6.5" width="4.5" height="3.5" rx=".8" fill="currentColor" stroke="none"/></svg>',
  back: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.4" stroke-linecap="round" stroke-linejoin="round"><path d="M15 5l-7 7 7 7"/></svg>',
  plus: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><path d="M12 5v14M5 12h14"/></svg>',
  search: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round"><circle cx="11" cy="11" r="6.5"/><path d="M20 20l-4.2-4.2"/></svg>',
  expand: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M4 9V4h5M20 9V4h-5M4 15v5h5M20 15v5h-5"/></svg>',
  shrink: '<svg viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="2.2" stroke-linecap="round" stroke-linejoin="round"><path d="M9 4v5H4M15 4v5h5M9 20v-5H4M15 20v-5h5"/></svg>',
}

const fmt = (ms) => { const s = Math.max(0, Math.floor((ms || 0) / 1000)); return Math.floor(s / 60) + ':' + String(s % 60).padStart(2, '0') }
const esc = (s) => String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]))
const sleep = (ms) => new Promise((r) => setTimeout(r, ms))

let toastT = 0
function toast(msg) {
  const t = $('toast'); t.textContent = msg; t.classList.add('on')
  clearTimeout(toastT); toastT = setTimeout(() => t.classList.remove('on'), 2600)
}

// ---------------------------------------------------------------- API Spotify

async function api(method, path, body, retry = true) {
  const token = await H.token()
  if (!token) { showLogin(); throw new Error('déconnecté') }
  const res = await fetch('https://api.spotify.com/v1' + path, {
    method,
    headers: { Authorization: 'Bearer ' + token, ...(body ? { 'Content-Type': 'application/json' } : {}) },
    body: body ? JSON.stringify(body) : undefined,
  })
  if (res.status === 401 && retry) return api(method, path, body, false)
  if (res.status === 429 && retry) { await sleep((+res.headers.get('Retry-After') || 2) * 1000); return api(method, path, body, false) }
  if (res.status === 204 || res.status === 202) return null
  const txt = await res.text()
  const j = txt ? (() => { try { return JSON.parse(txt) } catch { return null } })() : null
  if (!res.ok) {
    const msg = (j && j.error && j.error.message) || ('Erreur ' + res.status)
    const e = new Error(msg); e.status = res.status; e.reason = j && j.error && j.error.reason
    throw e
  }
  return j
}

function explain(e) {
  if (!e) return
  if (e.reason === 'PREMIUM_REQUIRED' || /premium/i.test(e.message)) toast('Il faut Spotify Premium pour ça')
  else if (e.reason === 'NO_ACTIVE_DEVICE' || e.status === 404) toast('Aucun appareil actif : choisis-en un en bas')
  else if (e.message !== 'déconnecté') toast('Spotify : ' + e.message)
}

// ---------------------------------------------------------------- état

const S = {
  playing: false, progress: 0, at: 0, duration: 0,
  item: null, device: null, shuffle: false, repeat: 'off',
  liked: false, trackId: null, queue: [], lastQueueFor: null,
  dragging: false, volTouchedAt: 0, holdUntil: 0,
}

function pos() {
  if (!S.item) return 0
  const p = S.playing ? S.progress + (performance.now() - S.at) : S.progress
  return Math.min(p, S.duration)
}

// ---------------------------------------------------------------- écrans

function showLogin() {
  $('player').hidden = true; $('login').hidden = false
  setBg(null)
}
function showPlayer() { $('login').hidden = true; $('player').hidden = false }

$('loginBtn').onclick = async () => {
  $('loginErr').textContent = ''
  $('loginBtn').textContent = 'Connexion dans ton navigateur…'
  const r = await H.login()
  $('loginBtn').textContent = 'Se connecter à Spotify'
  if (r && r.ok) { showPlayer(); poll(true) } else $('loginErr').textContent = (r && r.error) || ''
}
$('logout').onclick = async () => { await H.logout(); showLogin() }

// barre de titre
$('wmin').innerHTML = I.min; $('wmax').innerHTML = I.max; $('wclose').innerHTML = I.close
$('wmini').innerHTML = I.pip; $('wmini').onclick = () => H.openMini()
$('wmin').onclick = () => H.minimize(); $('wmax').onclick = () => H.maximize(); $('wclose').onclick = () => H.close()
H.onMax((m) => { $('wmax').innerHTML = m ? I.unmax : I.max })

// ---------------------------------------------------------------- affichage

let bgFlip = false
let bgUrl = null
function setBg(url) {
  if (url === bgUrl) return
  bgUrl = url
  const a = $('bgimg'), b = $('bgimg2')
  const show = bgFlip ? a : b, hide = bgFlip ? b : a
  bgFlip = !bgFlip
  hide.classList.remove('on')
  if (!url) { show.classList.remove('on'); return }
  show.onload = () => show.classList.add('on')
  show.src = url
}

function imgOf(item, small) {
  const imgs = (item && (item.album ? item.album.images : item.images)) || []
  if (!imgs.length) return null
  return small ? (imgs[imgs.length - 1] || imgs[0]).url : imgs[0].url
}
function artistsOf(item) {
  if (!item) return ''
  if (item.artists) return item.artists.map((a) => a.name).join(', ')
  if (item.show) return item.show.name
  return ''
}

function renderTrack() {
  const it = S.item
  $('title').textContent = it ? it.name : 'Rien en lecture'
  if (it && it.artists) {
    $('artist').innerHTML = it.artists.map((a) => `<a href="#" data-url="${esc(a.external_urls && a.external_urls.spotify)}">${esc(a.name)}</a>`).join(', ')
  } else $('artist').textContent = it ? artistsOf(it) : 'Lance un son sur ton téléphone ou ton PC, ou choisis un appareil en bas'
  const url = imgOf(it)
  const cover = $('cover')
  if (url) {
    if (cover.dataset.src !== url) { cover.classList.remove('on'); cover.onload = () => cover.classList.add('on'); cover.src = url; cover.dataset.src = url }
    $('coverEmpty').innerHTML = ''
  } else { cover.classList.remove('on'); cover.dataset.src = ''; $('coverEmpty').innerHTML = I.note }
  setBg(url)
  $('dur').textContent = fmt(S.duration)
  document.title = it ? `${it.name} · ${artistsOf(it)}` : 'Hush'
  $('like').disabled = !it || !S.trackId
}
$('artist').addEventListener('click', (e) => {
  const a = e.target.closest('a'); if (!a) return
  e.preventDefault(); if (a.dataset.url) H.open(a.dataset.url)
})

function renderControls() {
  $('play').innerHTML = S.playing ? I.pause : I.play
  $('play').title = S.playing ? 'Pause' : 'Lecture'
  $('shuffle').classList.toggle('on', S.shuffle)
  $('repeat').classList.toggle('on', S.repeat !== 'off')
  $('repeat').innerHTML = S.repeat === 'track' ? I.repeat1 : I.repeat
  $('like').innerHTML = S.liked ? I.heart : I.heartO
  $('like').classList.toggle('liked', S.liked)
  document.querySelector('.coverWrap').classList.toggle('paused', !S.playing && !!S.item)
  const d = S.device
  $('devName').textContent = d ? d.name : 'Choisir un appareil'
  $('devIc').innerHTML = devIcon(d && d.type)
  const volOk = d && d.supports_volume !== false && d.volume_percent != null
  $('volBox').classList.toggle('off', !volOk)
  if (volOk && performance.now() - S.volTouchedAt > 2500) setVolUi(d.volume_percent)
  document.querySelectorAll('.eq').forEach((e) => e.classList.toggle('paused', !S.playing))
  sendMini()
}

function devIcon(type) {
  const t = (type || '').toLowerCase()
  return t === 'smartphone' || t === 'tablet' ? I.phone : t === 'computer' ? I.computer : t ? I.speaker : I.speaker
}

function tick() {
  if (!S.dragging) {
    const p = pos()
    const f = S.duration ? p / S.duration : 0
    $('fill').style.width = (f * 100) + '%'
    $('knob').style.left = (f * 100) + '%'
    $('pos').textContent = fmt(p)
  }
  syncLyrics()
  requestAnimationFrame(tick)
}

function rowHtml(t, i, now) {
  const img = imgOf(t, true)
  return `<div class="row" data-i="${i}">
    ${img ? `<img src="${esc(img)}" alt="" loading="lazy">` : '<div class="noimg"></div>'}
    <div class="t"><b>${now ? `<span class="eq${S.playing ? '' : ' paused'}"><i></i><i></i><i></i></span> ` : ''}${esc(t.name)}</b><span>${esc(artistsOf(t))}</span></div>
    <div class="d">${fmt(t.duration_ms)}</div>
  </div>`
}

function renderQueue() {
  $('nowRow').innerHTML = S.item ? rowHtml(S.item, -1, true) : '<div class="empty">Rien en lecture.</div>'
  const q = S.queue
  $('queue').innerHTML = q.length ? q.map((t, i) => rowHtml(t, i, false)).join('')
    : `<div class="empty">${S.item ? 'Rien après ce son. Spotify enchaînera sur des sons proches.' : 'La file apparaîtra ici.'}</div>`
}

// clic sur un son de la file : on avance jusqu'à lui
let skipping = false
$('queue').addEventListener('click', async (e) => {
  const r = e.target.closest('.row'); if (!r || skipping) return
  const n = +r.dataset.i + 1
  if (n > 20) return toast('Trop loin dans la file')
  skipping = true
  try {
    for (let k = 0; k < n; k++) { await api('POST', '/me/player/next'); await sleep(180) }
  } catch (err) { explain(err) }
  skipping = false
  setTimeout(() => poll(true), 400)
})

// ---------------------------------------------------------------- lecture

async function refreshQueue() {
  try {
    const j = await api('GET', '/me/player/queue')
    S.queue = ((j && j.queue) || []).filter(Boolean).slice(0, 40)
  } catch { S.queue = [] }
  renderQueue()
}

async function refreshLiked() {
  if (!S.trackId) { S.liked = false; return renderControls() }
  const id = S.trackId
  let v = null
  try { const j = await api('GET', '/me/library/contains?uris=' + encodeURIComponent('spotify:track:' + id)); v = Array.isArray(j) ? !!j[0] : null } catch {}
  if (v === null) { try { const j = await api('GET', '/me/tracks/contains?ids=' + id); v = Array.isArray(j) ? !!j[0] : false } catch { v = false } }
  if (id === S.trackId) { S.liked = v; renderControls() }
}

let polling = false
async function poll(force) {
  if (polling && !force) return
  polling = true
  try {
    const j = await api('GET', '/me/player?additional_types=episode')
    if (performance.now() < S.holdUntil && !force) return
    if (!j || !j.item) {
      const had = !!S.item
      S.item = null; S.playing = false; S.duration = 0; S.progress = 0; S.trackId = null
      S.device = j && j.device ? j.device : null
      if (had || force) { renderTrack(); S.queue = []; renderQueue() }
      renderControls()
      return
    }
    const id = j.item.id || j.item.uri
    const changed = id !== (S.item && (S.item.id || S.item.uri))
    S.item = j.item; S.duration = j.item.duration_ms || 0
    S.playing = !!j.is_playing
    if (!S.dragging) { S.progress = j.progress_ms || 0; S.at = performance.now() }
    S.shuffle = !!j.shuffle_state; S.repeat = j.repeat_state || 'off'
    S.device = j.device || null
    S.trackId = j.item.type === 'track' ? j.item.id : null
    if (changed || force) {
      renderTrack(); renderQueue(); refreshQueue(); refreshLiked(); loadLyrics()
    }
    renderControls()
  } catch (e) {
    if (e.message !== 'déconnecté') console.warn(e)
  } finally { polling = false }
}

// une action : on met l'écran à jour tout de suite, puis on demande à Spotify
async function act(fn, optimistic) {
  if (optimistic) { optimistic(); renderControls() }
  S.holdUntil = performance.now() + 1200
  try { await fn() } catch (e) { explain(e) }
  setTimeout(() => poll(true), 500)
}

$('play').onclick = () => {
  const was = S.playing
  act(() => api('PUT', was ? '/me/player/pause' : '/me/player/play'), () => { S.progress = pos(); S.at = performance.now(); S.playing = !was })
}
$('next').onclick = () => act(() => api('POST', '/me/player/next'))
$('prev').onclick = () => act(() => api('POST', '/me/player/previous'))
$('shuffle').onclick = () => { const v = !S.shuffle; act(() => api('PUT', '/me/player/shuffle?state=' + v), () => { S.shuffle = v }).then(refreshQueue) }
$('repeat').onclick = () => {
  const v = S.repeat === 'off' ? 'context' : S.repeat === 'context' ? 'track' : 'off'
  act(() => api('PUT', '/me/player/repeat?state=' + v), () => { S.repeat = v })
}
$('like').onclick = async () => {
  if (!S.trackId) return
  const v = !S.liked, id = S.trackId
  S.liked = v; renderControls()
  try {
    try { await api(v ? 'PUT' : 'DELETE', '/me/library?uris=' + encodeURIComponent('spotify:track:' + id)) }
    catch { await api(v ? 'PUT' : 'DELETE', '/me/tracks', { ids: [id] }) }
    toast(v ? 'Ajouté à tes titres likés' : 'Retiré de tes titres likés')
  } catch (e) { S.liked = !v; renderControls(); explain(e) }
}

// barre de progression : clic ou glisser
;(() => {
  const bar = $('bar')
  const at = (e) => { const r = bar.getBoundingClientRect(); return Math.min(1, Math.max(0, (e.clientX - r.left) / r.width)) }
  const show = (f) => { $('fill').style.width = f * 100 + '%'; $('knob').style.left = f * 100 + '%'; $('pos').textContent = fmt(f * S.duration) }
  bar.addEventListener('pointerdown', (e) => {
    if (!S.item) return
    S.dragging = true; bar.classList.add('drag'); bar.setPointerCapture(e.pointerId); show(at(e))
  })
  bar.addEventListener('pointermove', (e) => { if (S.dragging) show(at(e)) })
  bar.addEventListener('pointerup', (e) => {
    if (!S.dragging) return
    const ms = Math.round(at(e) * S.duration)
    S.dragging = false; bar.classList.remove('drag')
    act(() => api('PUT', '/me/player/seek?position_ms=' + ms), () => { S.progress = ms; S.at = performance.now() })
  })
})()

// volume
function setVolUi(v) { const r = $('vol'); r.value = v; r.style.setProperty('--v', v + '%') }
let volT = 0
$('vol').addEventListener('input', (e) => {
  const v = +e.target.value
  setVolUi(v); S.volTouchedAt = performance.now()
  if (S.device) S.device.volume_percent = v
  clearTimeout(volT)
  volT = setTimeout(() => api('PUT', '/me/player/volume?volume_percent=' + v).catch(explain), 160)
})
$('volIc').innerHTML = I.vol

// appareils
$('deviceBtn').onclick = async (e) => {
  e.stopPropagation()
  const box = $('devices')
  if (!box.hidden) { box.hidden = true; return }
  let list = []
  try { list = ((await api('GET', '/me/player/devices')) || {}).devices || [] } catch (err) { explain(err) }
  box.innerHTML = '<h3>Écouter sur</h3>' + (list.length ? list.map((d) => `
    <button class="dev${d.is_active ? ' on' : ''}" data-id="${esc(d.id)}">${devIcon(d.type)}
      <span>${esc(d.name)}<small>${d.is_active ? 'En cours' : esc(d.type === 'Smartphone' ? 'Téléphone' : d.type === 'Computer' ? 'Ordinateur' : d.type)}</small></span></button>`).join('')
    : '<div class="empty">Aucun appareil trouvé. Ouvre Spotify sur ton téléphone ou ton PC.</div>')
  const r = $('deviceBtn').getBoundingClientRect()
  box.style.left = r.left + 'px'
  box.style.bottom = (window.innerHeight - r.top + 10) + 'px'
  box.hidden = false
}
$('devices').addEventListener('click', (e) => {
  const b = e.target.closest('.dev'); if (!b) return
  $('devices').hidden = true
  act(() => api('PUT', '/me/player', { device_ids: [b.dataset.id], play: true }))
})
document.addEventListener('click', (e) => { if (!e.target.closest('#devices')) $('devices').hidden = true })

// clavier : espace, flèches (±10 s), Ctrl+flèches (son précédent / suivant), haut/bas (volume)
document.addEventListener('keydown', (e) => {
  if ($('player').hidden || e.target.tagName === 'INPUT') return
  if (e.code === 'Space') { e.preventDefault(); $('play').click() }
  else if (e.ctrlKey && (e.key === 'f' || e.key === 'k')) { e.preventDefault(); setTab('search'); $('q').focus(); $('q').select() }
  else if (!e.ctrlKey && (e.key === 'f' || e.key === 'F') && tab === 'lyrics') toggleLyrFull()
  else if (e.key === 'Escape' && document.body.classList.contains('lyrFull')) toggleLyrFull()
  else if (e.ctrlKey && e.key === 'ArrowRight') $('next').click()
  else if (e.ctrlKey && e.key === 'ArrowLeft') $('prev').click()
  else if (e.key === 'ArrowRight' || e.key === 'ArrowLeft') {
    if (!S.item) return
    const ms = Math.max(0, Math.min(S.duration - 1000, pos() + (e.key === 'ArrowRight' ? 10000 : -10000)))
    act(() => api('PUT', '/me/player/seek?position_ms=' + Math.round(ms)), () => { S.progress = ms; S.at = performance.now() })
  } else if (e.key === 'ArrowUp' || e.key === 'ArrowDown') {
    const r = $('vol'); if ($('volBox').classList.contains('off')) return
    r.value = Math.max(0, Math.min(100, +r.value + (e.key === 'ArrowUp' ? 5 : -5)))
    r.dispatchEvent(new Event('input'))
  }
})

// ---------------------------------------------------------------- onglets du panneau

let tab = 'queue'
function setTab(t) {
  tab = t
  document.querySelectorAll('#tabs button').forEach((b) => b.classList.toggle('on', b.dataset.tab === t))
  for (const k of ['queue', 'lyrics', 'lib', 'search', 'eq']) $('pane-' + k).hidden = k !== t
  if (t === 'eq') eqOpen()
  if (t === 'lib' && !libLoaded) openLibHome()
  if (t === 'lyrics') { lastLyr = -2; syncLyrics() }
  if (t !== 'lyrics' && document.body.classList.contains('lyrFull')) toggleLyrFull()
}
$('tabs').addEventListener('click', (e) => { const b = e.target.closest('button'); if (b) setTab(b.dataset.tab) })

// ---------------------------------------------------------------- lancer de la musique

/** Lance la lecture ; si aucun appareil n'est actif, on prend le premier disponible. */
async function playBody(body) {
  try { await api('PUT', '/me/player/play', body) }
  catch (e) {
    if (e.status === 404 || e.reason === 'NO_ACTIVE_DEVICE') {
      const d = (((await api('GET', '/me/player/devices')) || {}).devices || [])[0]
      if (!d) throw e
      await api('PUT', '/me/player/play?device_id=' + encodeURIComponent(d.id), body)
    } else throw e
  }
}
const playIt = (body) => act(() => playBody(body))
const enqueue = async (uri, name) => {
  try { await api('POST', '/me/player/queue?uri=' + encodeURIComponent(uri)); toast('« ' + name + ' » ajouté à la file'); setTimeout(refreshQueue, 500) } catch (e) { explain(e) }
}

/** Une liste de sons cliquables (lecture au clic, + pour la file). */
function trackRows(list, ctx) {
  return list.map((t, i) => `<div class="row" data-kind="track" data-i="${i}">
    ${imgOf(t, true) ? `<img src="${esc(imgOf(t, true))}" alt="" loading="lazy">` : '<div class="noimg"></div>'}
    <div class="t"><b>${esc(t.name)}</b><span>${esc(artistsOf(t))}</span></div>
    <button class="act" data-q="${i}" title="Ajouter à la file">${I.plus}</button>
    <div class="d">${fmt(t.duration_ms)}</div>
  </div>`).join('')
}

function bindTracks(el, list, ctxUri) {
  el.onclick = (e) => {
    const q = e.target.closest('[data-q]')
    if (q) { const t = list[+q.dataset.q]; return enqueue(t.uri, t.name) }
    const r = e.target.closest('.row[data-kind="track"]'); if (!r) return
    const t = list[+r.dataset.i]
    if (ctxUri) playIt({ context_uri: ctxUri, offset: { uri: t.uri } })
    else playIt({ uris: list.slice(+r.dataset.i, +r.dataset.i + 50).map((x) => x.uri) })
  }
}

// ---------------------------------------------------------------- bibliothèque

let libLoaded = false
const LIKED = { name: 'Titres likés', liked: true }
let libCache = null

async function openLibHome() {
  libLoaded = true
  $('libHead').innerHTML = ''
  const box = $('lib')
  box.innerHTML = '<div class="empty">Chargement…</div>'
  try {
    if (!libCache) {
      const [pl, al] = await Promise.all([
        api('GET', '/me/playlists?limit=50').catch(() => null),
        api('GET', '/me/albums?limit=50').catch(() => null),
      ])
      // toutes les playlists (Spotify en donne 50 par page)
      let playlists = ((pl && pl.items) || []).filter(Boolean)
      let next = pl && pl.next
      while (next && playlists.length < 400) {
        const j = await api('GET', next.replace('https://api.spotify.com/v1', '')).catch(() => null)
        if (!j) break
        playlists = playlists.concat((j.items || []).filter(Boolean)); next = j.next
      }
      libCache = { playlists, albums: ((al && al.items) || []).map((x) => x.album).filter(Boolean) }
    }
    const { playlists, albums } = libCache
    const row = (kind, i, img, name, sub, round) => `<div class="row" data-kind="${kind}" data-i="${i}">
      ${img ? `<img src="${esc(img)}" alt="" loading="lazy"${round ? ' class="rnd"' : ''}>` : '<div class="noimg"></div>'}
      <div class="t"><b>${esc(name)}</b><span>${esc(sub)}</span></div></div>`
    box.innerHTML =
      `<div class="row" data-kind="liked"><div class="noimg" style="background:linear-gradient(135deg,#4f3bd6,#9be3c4);display:grid;place-items:center;color:#fff">${I.heart}</div><div class="t"><b>Titres likés</b><span>Playlist</span></div></div>` +
      (playlists.length ? '<div class="label">Playlists</div>' + playlists.map((p, i) => row('pl', i, imgOf(p, true), p.name, 'Playlist · ' + ((p.owner && p.owner.display_name) || ''))).join('') : '') +
      (albums.length ? '<div class="label">Albums</div>' + albums.map((a, i) => row('al', i, imgOf(a, true), a.name, 'Album · ' + artistsOf(a))).join('') : '')
    box.onclick = (e) => {
      const r = e.target.closest('.row'); if (!r) return
      if (r.dataset.kind === 'liked') openList(LIKED)
      else if (r.dataset.kind === 'pl') openList({ playlist: playlists[+r.dataset.i] })
      else if (r.dataset.kind === 'al') openList({ album: albums[+r.dataset.i] })
    }
  } catch (e) { box.innerHTML = '<div class="empty">Impossible de charger ta bibliothèque.</div>' }
}

async function openList(src) {
  const box = $('lib')
  box.innerHTML = '<div class="empty">Chargement…</div>'
  let name, img, sub, ctx = null, tracks = []
  try {
    if (src.liked) {
      name = 'Titres likés'; sub = 'Tes sons likés'
      const j = await api('GET', '/me/tracks?limit=50&market=from_token')
      tracks = ((j && j.items) || []).map((x) => x.track).filter(Boolean)
    } else if (src.playlist) {
      const p = src.playlist
      name = p.name; img = imgOf(p, false); ctx = p.uri; sub = 'Playlist'
      let j = await api('GET', `/playlists/${p.id}/items?limit=50&market=from_token`).catch(() => null)
      if (!j) j = await api('GET', `/playlists/${p.id}/tracks?limit=50&market=from_token`).catch(() => null)
      tracks = ((j && j.items) || []).map((x) => x.item || x.track).filter((t) => t && t.uri)
    } else if (src.album) {
      const a = await api('GET', `/albums/${src.album.id}?market=from_token`)
      name = a.name; img = imgOf(a, false); ctx = a.uri; sub = 'Album · ' + artistsOf(a)
      tracks = ((a.tracks && a.tracks.items) || []).map((t) => ({ ...t, album: { images: a.images } }))
    } else if (src.artist) {
      const ar = src.artist
      name = ar.name; img = imgOf(ar, false); ctx = ar.uri; sub = 'Artiste'
      const j = await api('GET', `/artists/${ar.id}/top-tracks?market=from_token`).catch(() => null)
      tracks = (j && j.tracks) || []
      if (!tracks.length) {
        const s2 = await api('GET', '/search?type=track&limit=10&q=' + encodeURIComponent('artist:"' + ar.name + '"')).catch(() => null)
        tracks = (s2 && s2.tracks && s2.tracks.items) || []
      }
    }
  } catch (e) { box.innerHTML = '<div class="empty">Impossible d\u2019ouvrir cette liste.</div>'; return }
  $('libHead').innerHTML = `<button class="round ghost back" id="libBack" title="Retour">${I.back}</button>
    ${img ? `<img src="${esc(img)}" alt="">` : ''}
    <div class="t"><b>${esc(name)}</b><span>${esc(sub)} · ${tracks.length} titre${tracks.length > 1 ? 's' : ''}</span></div>
    <button class="round playAll" id="libPlay" title="Tout lire">${I.play}</button>`
  $('libBack').onclick = () => { if (src.fromSearch) { setTab('search') } openLibHome() }
  $('libPlay').onclick = () => tracks.length && (ctx ? playIt({ context_uri: ctx }) : playIt({ uris: tracks.map((t) => t.uri) }))
  box.innerHTML = tracks.length ? trackRows(tracks) : '<div class="empty">Aucun titre.</div>'
  box.scrollTop = 0
  bindTracks(box, tracks, src.artist ? null : ctx)
}

// ---------------------------------------------------------------- recherche

$('searchIc').innerHTML = I.search
let searchT = 0, searchN = 0
$('q').addEventListener('input', () => {
  clearTimeout(searchT)
  searchT = setTimeout(runSearch, 280)
})
$('q').addEventListener('keydown', (e) => { if (e.key === 'Escape') { $('q').value = ''; runSearch(); $('q').blur() } })

async function runSearch() {
  const q = $('q').value.trim()
  const box = $('results')
  const n = ++searchN
  if (!q) { box.innerHTML = '<div class="empty">Cherche un son, un artiste, un album ou une playlist.</div>'; return }
  let j
  try { j = await api('GET', '/search?type=track,artist,album,playlist&limit=10&market=from_token&q=' + encodeURIComponent(q)) }
  catch (e) { if (n === searchN) box.innerHTML = '<div class="empty">La recherche n\u2019a pas marché.</div>'; return }
  if (n !== searchN) return
  const tracks = ((j.tracks && j.tracks.items) || []).filter(Boolean)
  const artists = ((j.artists && j.artists.items) || []).filter(Boolean).slice(0, 4)
  const albums = ((j.albums && j.albums.items) || []).filter(Boolean).slice(0, 5)
  const pls = ((j.playlists && j.playlists.items) || []).filter(Boolean).slice(0, 5)
  const row = (kind, i, img, name, sub, round) => `<div class="row" data-kind="${kind}" data-i="${i}">
    ${img ? `<img src="${esc(img)}" alt="" loading="lazy"${round ? ' class="rnd"' : ''}>` : `<div class="noimg"${round ? ' style="border-radius:50%"' : ''}></div>`}
    <div class="t"><b>${esc(name)}</b><span>${esc(sub)}</span></div></div>`
  box.innerHTML =
    (tracks.length ? '<div class="label">Titres</div>' + trackRows(tracks) : '') +
    (artists.length ? '<div class="label">Artistes</div>' + artists.map((a, i) => row('ar', i, imgOf(a, true), a.name, 'Artiste', true)).join('') : '') +
    (albums.length ? '<div class="label">Albums</div>' + albums.map((a, i) => row('al', i, imgOf(a, true), a.name, 'Album · ' + artistsOf(a))).join('') : '') +
    (pls.length ? '<div class="label">Playlists</div>' + pls.map((p, i) => row('pl', i, imgOf(p, true), p.name, 'Playlist · ' + ((p.owner && p.owner.display_name) || ''))).join('') : '') ||
    '<div class="empty">Rien trouvé.</div>'
  box.scrollTop = 0
  box.onclick = (e) => {
    const qb = e.target.closest('[data-q]')
    if (qb) { const t = tracks[+qb.dataset.q]; return enqueue(t.uri, t.name) }
    const r = e.target.closest('.row'); if (!r) return
    const i = +r.dataset.i
    if (r.dataset.kind === 'track') playIt({ uris: [tracks[i].uri] })
    else { setTab('lib'); openList(r.dataset.kind === 'ar' ? { artist: artists[i] } : r.dataset.kind === 'al' ? { album: albums[i] } : { playlist: pls[i] }) }
  }
}

// ---------------------------------------------------------------- paroles (LRCLIB, comme sur le téléphone)

let lyr = { key: null, lines: [], plain: false }
let lastLyr = -2

function cleanTitle(t) { return String(t || '').replace(/\s*[\(\[](feat|ft|with|prod)[^\)\]]*[\)\]]/ig, '').replace(/\s+-\s+.*(remaster|version|edit|live).*$/i, '').trim() }

function parseLrc(txt) {
  const out = []
  for (const line of String(txt || '').split('\n')) {
    const m = [...line.matchAll(/\[(\d+):(\d+(?:\.\d+)?)\]/g)]
    if (!m.length) continue
    const text = line.replace(/\[[^\]]*\]/g, '').trim()
    for (const x of m) out.push({ t: (+x[1] * 60 + parseFloat(x[2])) * 1000, text })
  }
  return out.sort((a, b) => a.t - b.t)
}

async function loadLyrics() {
  const it = S.item
  const box = $('lyrics')
  lastLyr = -2
  if (!it || !it.artists) { lyr = { key: null, lines: [], plain: false }; box.innerHTML = '<div class="empty">Pas de paroles.</div>'; return }
  const key = it.id
  if (lyr.key === key) return
  lyr = { key, lines: [], plain: false }
  box.innerHTML = '<div class="empty">Je cherche les paroles…</div>'
  const title = cleanTitle(it.name), artist = it.artists[0].name
  let r = null
  try {
    const u = 'https://lrclib.net/api/get?' + new URLSearchParams({ track_name: title, artist_name: artist, album_name: (it.album && it.album.name) || '', duration: Math.round((it.duration_ms || 0) / 1000) })
    const res = await fetch(u)
    if (res.ok) r = await res.json()
    if (!r || (!r.syncedLyrics && !r.plainLyrics)) {
      const res2 = await fetch('https://lrclib.net/api/search?' + new URLSearchParams({ track_name: title, artist_name: artist }))
      const arr = res2.ok ? await res2.json() : []
      r = arr.find((x) => x.syncedLyrics) || arr[0] || null
    }
  } catch {}
  if (lyr.key !== key) return
  if (r && r.syncedLyrics) {
    lyr.lines = parseLrc(r.syncedLyrics)
    box.classList.remove('plain')
    box.innerHTML = lyr.lines.map((l, i) => `<div class="ly${l.text ? '' : ' gap'}" data-i="${i}">${l.text ? esc(l.text) : '• • •'}</div>`).join('')
    $('lyrSrc').textContent = 'Paroles synchronisées'
  } else if (r && r.plainLyrics) {
    lyr.plain = true
    box.classList.add('plain')
    box.innerHTML = r.plainLyrics.split('\n').map((l) => `<div class="ly">${esc(l) || '&nbsp;'}</div>`).join('')
    $('lyrSrc').textContent = 'Paroles (non synchronisées)'
    box.scrollTop = 0
  } else {
    box.classList.remove('plain')
    box.innerHTML = '<div class="empty">Pas de paroles trouvées pour ce son.</div>'
    $('lyrSrc').textContent = 'Paroles'
  }
}

function syncLyrics() {
  if (tab !== 'lyrics' || !lyr.lines.length || lyr.plain) return
  const p = pos() + 250
  let i = -1
  for (let k = 0; k < lyr.lines.length; k++) { if (lyr.lines[k].t <= p) i = k; else break }
  if (i === lastLyr) return
  lastLyr = i
  const els = $('lyrics').children
  for (let k = 0; k < els.length; k++) { els[k].classList.toggle('on', k === i); els[k].classList.toggle('past', k < i) }
  const el = els[Math.max(0, i)]
  if (el) { const box = $('lyrics'); box.scrollTop = el.offsetTop - box.clientHeight * 0.38 }
}
$('lyrics').addEventListener('click', (e) => {
  const l = e.target.closest('.ly[data-i]'); if (!l || lyr.plain) return
  const ms = Math.max(0, Math.round(lyr.lines[+l.dataset.i].t))
  act(() => api('PUT', '/me/player/seek?position_ms=' + ms), () => { S.progress = ms; S.at = performance.now() })
})
function toggleLyrFull() {
  const on = document.body.classList.toggle('lyrFull')
  $('lyrFull').innerHTML = on ? I.shrink : I.expand
  lastLyr = -2
}
$('lyrFull').innerHTML = I.expand
$('lyrFull').onclick = toggleLyrFull

// ---------------------------------------------------------------- mini-lecteur flottant

let miniSent = ''
function sendMini(force) {
  const it = S.item
  const m = { title: it ? it.name : 'Rien en lecture', artist: it ? artistsOf(it) : '', cover: imgOf(it, false), playing: S.playing, progress: pos(), duration: S.duration, liked: S.liked }
  const k = JSON.stringify([m.title, m.artist, m.cover, m.playing, m.liked, Math.round(m.progress / 5000)])
  if (!force && k === miniSent) return
  miniSent = k
  H.miniState(m)
}
H.onMiniCmd((c) => {
  if (c === 'play') $('play').click()
  else if (c === 'next') $('next').click()
  else if (c === 'prev') $('prev').click()
  else if (c === 'like') $('like').click()
  else if (c === 'hello') sendMini(true)
})

// ---------------------------------------------------------------- égaliseur (appliqué par Equalizer APO, gratuit, à tout le son du PC)

const FREQS = [31, 62, 125, 250, 500, 1000, 2000, 4000, 8000, 16000]
const LABELS = ['31', '62', '125', '250', '500', '1k', '2k', '4k', '8k', '16k']
const PRESETS = [
  ['flat', 'Plat', [0, 0, 0, 0, 0, 0, 0, 0, 0, 0]],
  ['bass', 'Basses', [6, 5.5, 4, 2, 0, 0, 0, 0, 0, 0]],
  ['rap', 'Rap', [5, 4.5, 3, 1, -1, -1, 0, 1.5, 2, 1.5]],
  ['voice', 'Voix', [-2, -2, -1, 0, 1, 2.5, 3, 2.5, 1, 0]],
  ['treble', 'Aigus', [0, 0, 0, 0, 0, 0, 1, 2.5, 4, 5]],
  ['party', 'Soirée', [5, 4, 2, 0, -2, -2, 0, 2, 3.5, 4]],
  ['night', 'Nuit', [-1, -1, 0, 0, 0, 0, -1, -2, -3, -4]],
]
const EQ = Object.assign({ on: true, preset: 'flat', gains: Array(10).fill(0), custom: Array(10).fill(0), fixOn: true, fix: null }, (() => { try { return JSON.parse(localStorage.getItem('hushEq') || '{}') } catch { return {} } })())
const saveEq = () => { try { localStorage.setItem('hushEq', JSON.stringify(EQ)) } catch {} }

function interp(pts, f) {
  if (!pts.length) return 0
  if (f <= pts[0][0]) return pts[0][1]
  if (f >= pts[pts.length - 1][0]) return pts[pts.length - 1][1]
  let lo = 0, hi = pts.length - 1
  while (hi - lo > 1) { const m = (lo + hi) >> 1; if (pts[m][0] <= f) lo = m; else hi = m }
  const t = (Math.log(f) - Math.log(pts[lo][0])) / (Math.log(pts[hi][0]) - Math.log(pts[lo][0]))
  const sm = t * t * (3 - 2 * t)
  return pts[lo][1] + (pts[hi][1] - pts[lo][1]) * sm
}
const userAt = (f) => interp(FREQS.map((x, i) => [x, EQ.gains[i]]), f)
const totalAt = (f) => (EQ.on ? userAt(f) : 0) + (EQ.fixOn && EQ.fix ? interp(EQ.fix.curve, f) : 0)

let apoOk = false
async function eqOpen() {
  const st = await (H.eqStatus ? H.eqStatus() : { installed: false })
  apoOk = st.installed
  $('apo').className = 'apo'
  $('apo').innerHTML = apoOk ? '' : `<b>Une étape avant que ça marche :</b> Hush ne touche pas au son de Spotify directement. Il passe par <b>Equalizer APO</b>, un égaliseur gratuit pour Windows.
    À l’installation, coche la sortie que tu utilises (tes écouteurs, ton casque, tes enceintes), puis redémarre le PC. Ensuite Hush s’occupe de tout.<br>
    <button class="pill primary" id="apoGet">Télécharger Equalizer APO</button>`
  if (!apoOk) $('apoGet').onclick = () => H.open('https://sourceforge.net/projects/equalizerapo/')
  renderEq()
}

function renderEq() {
  $('eqOn').checked = EQ.on
  $('fixOn').checked = EQ.fixOn
  $('presets').innerHTML = PRESETS.map(([id, label]) => `<button data-p="${id}" class="${EQ.preset === id ? 'on' : ''}">${label}</button>`).join('') +
    (EQ.custom.some((g) => g) ? `<button data-p="custom" class="${EQ.preset === 'custom' ? 'on' : ''}">Perso</button>` : '')
  $('eqLabels').innerHTML = LABELS.map((l) => `<span>${l}</span>`).join('')
  drawEq()
  $('fixInfo').innerHTML = EQ.fix
    ? `Corrigé pour : <b>${esc(EQ.fix.model)}</b>. ${EQ.fixOn ? '' : '(coupée)'}<br><span style="color:var(--txt3)">Profil AutoEQ, mesuré en labo. Il s’applique à la sortie choisie dans Equalizer APO.</span>`
    : 'Choisis ton modèle : Hush corrige son son pour qu’il sonne juste (profils AutoEQ mesurés en labo).'
}

let dragBand = -1
function drawEq() {
  const svg = $('eqGraph')
  const r = svg.getBoundingClientRect()
  const W = Math.max(200, r.width), Hh = Math.max(120, r.height), pad = 18, mid = Hh / 2
  svg.setAttribute('viewBox', `0 0 ${W} ${Hh}`)
  const y = (db) => mid - db / 12 * (mid - pad)
  const x = (i) => (i + 0.5) / 10 * W
  const xf = (f) => (Math.log2(f / 31) + 0.5) / 10 * W
  const curve = (fn) => { let p = ''; for (let k = 0; k <= 90; k++) { const f = 31 * Math.pow(2, (k / 90) * 9); p += (k ? 'L' : 'M') + xf(f).toFixed(1) + ' ' + y(fn(f)).toFixed(1) } return p }
  const g = (f) => (EQ.on ? userAt(f) : 0)
  const path = curve(g)
  const fill = `M${xf(31).toFixed(1)} ${mid}` + path.replace(/^M/, 'L') + `L${xf(31 * 512).toFixed(1)} ${mid}Z`
  const fixPath = EQ.fix && EQ.fixOn ? curve((f) => interp(EQ.fix.curve, f)) : ''
  const accent = EQ.on ? '#5CBF63' : 'rgba(245,245,247,.3)'
  svg.innerHTML = `
    <defs><linearGradient id="eqf" x1="0" y1="0" x2="0" y2="1"><stop offset="0" stop-color="${accent}" stop-opacity=".35"/><stop offset=".5" stop-color="${accent}" stop-opacity=".04"/><stop offset="1" stop-color="${accent}" stop-opacity=".35"/></linearGradient></defs>
    ${[-12, -6, 6, 12].map((d) => `<line x1="0" x2="${W}" y1="${y(d)}" y2="${y(d)}" stroke="rgba(255,255,255,.05)"/>`).join('')}
    <line x1="0" x2="${W}" y1="${mid}" y2="${mid}" stroke="rgba(255,255,255,.16)"/>
    ${FREQS.map((_, i) => `<line x1="${x(i)}" x2="${x(i)}" y1="${pad}" y2="${Hh - pad}" stroke="rgba(255,255,255,${i === dragBand ? .22 : .07})" stroke-width="2" stroke-linecap="round"/>`).join('')}
    ${fixPath ? `<path d="${fixPath}" fill="none" stroke="rgba(255,255,255,.35)" stroke-width="1.5" stroke-dasharray="4 4"/>` : ''}
    <path d="${fill}" fill="url(#eqf)"/>
    <path d="${path}" fill="none" stroke="${accent}" stroke-width="2.5" stroke-linecap="round"/>
    ${EQ.gains.map((gg, i) => { const cy = y(EQ.on ? gg : 0), on = i === dragBand; return `${on ? `<circle cx="${x(i)}" cy="${cy}" r="15" fill="${accent}" opacity=".3"/>` : ''}<circle cx="${x(i)}" cy="${cy}" r="${on ? 8 : 6}" fill="#fff"/><circle cx="${x(i)}" cy="${cy}" r="${on ? 3.5 : 2.5}" fill="${accent}"/>` }).join('')}
    ${dragBand >= 0 ? `<text x="${Math.min(W - 30, Math.max(30, x(dragBand)))}" y="${y(EQ.gains[dragBand]) - 18 < 12 ? y(EQ.gains[dragBand]) + 28 : y(EQ.gains[dragBand]) - 18}" text-anchor="middle" fill="#fff" font-size="13" font-weight="800" font-family="Inter">${EQ.gains[dragBand] > 0 ? '+' : ''}${EQ.gains[dragBand]} dB</text>` : ''}`
}
window.addEventListener('resize', () => { if (tab === 'eq') drawEq() })

// glisser un point (le graphe est étiré en largeur : les points sont des ellipses compensées)
;(() => {
  const g = $('eqGraph')
  let startY = 0, startDb = 0
  const dbFrom = (e) => {
    const r = g.getBoundingClientRect()
    const h = r.height, mid = h / 2, pad = 18 / 200 * h
    return Math.max(-12, Math.min(12, Math.round((startDb - (e.clientY - startY) / (mid - pad) * 12) * 2) / 2))
  }
  g.addEventListener('pointerdown', (e) => {
    const r = g.getBoundingClientRect()
    dragBand = Math.min(9, Math.max(0, Math.floor((e.clientX - r.left) / r.width * 10)))
    startY = e.clientY; startDb = EQ.gains[dragBand]
    if (!EQ.on) { EQ.on = true; $('eqOn').checked = true }
    g.setPointerCapture(e.pointerId); drawEq()
  })
  g.addEventListener('pointermove', (e) => {
    if (dragBand < 0) return
    const v = dbFrom(e)
    if (v !== EQ.gains[dragBand]) { EQ.gains = EQ.gains.slice(); EQ.gains[dragBand] = v; EQ.custom = EQ.gains.slice(); EQ.preset = 'custom'; drawEq(); applyEqSoon() }
  })
  const end = () => { if (dragBand < 0) return; dragBand = -1; renderEq(); saveEq() }
  g.addEventListener('pointerup', end); g.addEventListener('pointercancel', end)
})()

$('presets').addEventListener('click', (e) => {
  const b = e.target.closest('[data-p]'); if (!b) return
  const id = b.dataset.p
  EQ.preset = id; EQ.gains = id === 'custom' ? EQ.custom.slice() : PRESETS.find((p) => p[0] === id)[2].slice()
  EQ.on = true; saveEq(); renderEq(); applyEq()
})
$('eqReset').onclick = () => { EQ.preset = 'flat'; EQ.gains = Array(10).fill(0); saveEq(); renderEq(); applyEq() }
$('eqOn').onchange = (e) => { EQ.on = e.target.checked; saveEq(); renderEq(); applyEq() }
$('fixOn').onchange = (e) => { EQ.fixOn = e.target.checked; saveEq(); renderEq(); applyEq() }

/** Le fichier lu par Equalizer APO : préampli (pour ne pas saturer) + la courbe totale. */
function apoText() {
  const pts = []
  for (let k = 0; k <= 120; k++) { const f = 20 * Math.pow(1000, k / 120); pts.push([Math.round(f), +totalAt(f).toFixed(2)]) }
  const max = Math.max(0, ...pts.map((p) => p[1]))
  const any = pts.some((p) => p[1] !== 0)
  return '# Écrit par Hush PC — ne pas modifier à la main\r\n' +
    (any ? `Preamp: ${(-max).toFixed(1)} dB\r\nGraphicEQ: ${pts.map((p) => p[0] + ' ' + p[1]).join('; ')}\r\n` : '# égaliseur à plat\r\n')
}
let eqT = 0
function applyEqSoon() { clearTimeout(eqT); eqT = setTimeout(applyEq, 120) }
let eqErrShown = false
async function applyEq() {
  if (!H.eqWrite || !apoOk) return
  const r = await H.eqWrite(apoText())
  if (!r.ok && !eqErrShown) {
    eqErrShown = true
    $('apo').className = 'apo warn'
    $('apo').innerHTML = `<b>Hush n’arrive pas à régler Equalizer APO.</b> ${esc(r.error)}. Lance Hush une fois en tant qu’administrateur (clic droit → Exécuter en tant qu’administrateur), puis ça marchera tout seul.`
  }
}

// AutoEQ : liste des modèles dans l'appli, courbe téléchargée une fois
$('fixIc').innerHTML = I.search
let models = null
async function loadModels() {
  if (models) return models
  try { const t = await H.eqModels(); models = t.split('\n').filter(Boolean).map((l) => { const [n, p] = l.split('\t'); return { name: n, path: p, key: n.toLowerCase().replace(/[^a-z0-9]/g, '') } }) } catch { models = [] }
  return models
}
let fixT = 0
$('fixQ').addEventListener('input', () => { clearTimeout(fixT); fixT = setTimeout(fixSearch, 150) })
async function fixSearch() {
  const words = $('fixQ').value.toLowerCase().split(/\s+/).map((w) => w.replace(/[^a-z0-9]/g, '')).filter(Boolean)
  if (!words.length) { $('fixRes').innerHTML = ''; return }
  const list = (await loadModels()).filter((m) => words.every((w) => m.key.includes(w))).sort((a, b) => a.name.length - b.name.length).slice(0, 8)
  $('fixRes').innerHTML = list.length ? list.map((m, i) => `<div class="row" data-i="${i}"><div class="t"><b>${esc(m.name)}</b></div></div>`).join('') : '<div class="empty">Aucun modèle trouvé.</div>'
  $('fixRes').onclick = async (e) => {
    const r = e.target.closest('.row'); if (!r) return
    const m = list[+r.dataset.i]
    r.querySelector('b').textContent = m.name + ' — téléchargement…'
    try {
      const last = m.path.split('/').pop()
      const res = await fetch(`https://raw.githubusercontent.com/jaakkopasanen/AutoEq/master/results/${m.path}/${last}%20GraphicEQ.txt`)
      if (!res.ok) throw new Error()
      const body = (await res.text()).split('GraphicEQ:')[1] || ''
      let pts = body.split(';').map((x) => x.trim().split(/\s+/).map(Number)).filter((a) => a.length >= 2 && a[0] > 0 && !isNaN(a[1])).sort((a, b) => a[0] - b[0])
      if (pts.length < 10) throw new Error()
      const ref = interp(pts, 1000)
      const step = Math.max(1, Math.floor(pts.length / 60))
      pts = pts.filter((_, i) => i % step === 0 || i === pts.length - 1).map(([f, g]) => [f, Math.max(-12, Math.min(12, g - ref))])
      EQ.fix = { model: m.name, curve: pts }; EQ.fixOn = true
      saveEq(); $('fixQ').value = ''; $('fixRes').innerHTML = ''; renderEq(); applyEq()
      toast('Correction ' + m.name + ' appliquée')
    } catch { toast('Impossible de télécharger la correction') ; fixSearch() }
  }
}

// ---------------------------------------------------------------- démarrage

$('prev').innerHTML = I.prev; $('next').innerHTML = I.next
$('shuffle').innerHTML = I.shuffle; $('repeat').innerHTML = I.repeat
renderControls(); renderTrack(); renderQueue(); runSearch()
requestAnimationFrame(tick)

;(async () => {
  const lg = await H.logged()
  if (lg === true) { showPlayer(); poll(true) }
  else {
    showLogin()
    if (lg === 'rescope') $('loginErr').textContent = 'Reconnecte-toi une fois : Hush a besoin d’un droit en plus pour voir tes playlists.'
  }
  // toutes les secondes quand la fenêtre est visible, toutes les 4 s sinon ; la file toutes les 15 s
  let n = 0
  setInterval(() => {
    if ($('player').hidden || window.__demo) return
    n++
    if (!document.hidden || n % 4 === 0) poll()
    if (n % 15 === 0 && S.item) refreshQueue()
    sendMini()
  }, 1000)
})()

// pour l'aperçu des captures
window.__hushDemo = (d) => {
  window.__demo = true
  showPlayer()
  Object.assign(S, d.state); S.at = performance.now()
  renderTrack(); renderControls(); renderQueue()
}
