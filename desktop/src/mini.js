// Hush PC — mini-lecteur flottant : il affiche l'état envoyé par la fenêtre principale et lui renvoie les ordres.
'use strict'
const $ = (id) => document.getElementById(id)
const H = window.hush
const I = {
  play: '<svg viewBox="0 0 24 24" fill="currentColor"><path d="M8 5.6v12.8c0 .8.9 1.3 1.6.9l10.2-6.4a1 1 0 0 0 0-1.8L9.6 4.7C8.9 4.3 8 4.8 8 5.6z"/></svg>',
  pause: '<svg viewBox="0 0 24 24" fill="currentColor"><rect x="6" y="4.5" width="4.2" height="15" rx="1.4"/><rect x="13.8" y="4.5" width="4.2" height="15" rx="1.4"/></svg>',
  prev: '<svg viewBox="0 0 24 24" fill="currentColor"><rect x="4.5" y="5" width="2.6" height="14" rx="1.1"/><path d="M19.5 6.3v11.4c0 .8-.9 1.3-1.6.8l-8.6-5.7a1 1 0 0 1 0-1.6l8.6-5.7c.7-.5 1.6 0 1.6.8z"/></svg>',
  next: '<svg viewBox="0 0 24 24" fill="currentColor"><rect x="16.9" y="5" width="2.6" height="14" rx="1.1"/><path d="M4.5 6.3v11.4c0 .8.9 1.3 1.6.8l8.6-5.7a1 1 0 0 0 0-1.6L6.1 5.5c-.7-.5-1.6 0-1.6.8z"/></svg>',
  expand: '<svg viewBox="0 0 14 14" fill="none" stroke="currentColor" stroke-width="1.8" stroke-linecap="round" stroke-linejoin="round"><path d="M8 2h4v4M6 12H2V8M12 2 8 6M2 12l4-4"/></svg>',
  close: '<svg viewBox="0 0 14 14" stroke="currentColor" stroke-width="1.8" stroke-linecap="round"><path d="M3.5 3.5l7 7M10.5 3.5l-7 7"/></svg>',
}
$('prev').innerHTML = I.prev; $('next').innerHTML = I.next; $('play').innerHTML = I.play
$('expand').innerHTML = I.expand; $('close').innerHTML = I.close
$('prev').onclick = () => H.miniCmd('prev')
$('next').onclick = () => H.miniCmd('next')
$('play').onclick = () => { S.playing = !S.playing; S.progress = pos(); S.at = performance.now(); draw(); H.miniCmd('play') }
$('expand').onclick = () => H.miniCmd('expand')
$('close').onclick = () => H.miniCmd('close')
$('card').addEventListener('dblclick', (e) => { if (!e.target.closest('button')) H.miniCmd('expand') })

const S = { playing: false, progress: 0, duration: 0, at: 0, cover: null }
const pos = () => Math.min(S.duration, S.playing ? S.progress + performance.now() - S.at : S.progress)

function draw() {
  $('play').innerHTML = S.playing ? I.pause : I.play
}

H.onMiniState((m) => {
  $('title').textContent = m.title
  $('artist').textContent = m.artist
  if (m.cover !== S.cover) {
    S.cover = m.cover
    $('cover').src = m.cover || ''
    const bg = $('bg'); bg.classList.remove('on')
    if (m.cover) { bg.onload = () => bg.classList.add('on'); bg.src = m.cover }
  }
  S.playing = m.playing; S.progress = m.progress; S.duration = m.duration; S.at = performance.now()
  draw()
})

;(function loop() {
  $('fill').style.width = (S.duration ? pos() / S.duration * 100 : 0) + '%'
  requestAnimationFrame(loop)
})()
