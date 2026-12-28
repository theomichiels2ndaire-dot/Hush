package com.theo.remote.ui

import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.Features
import com.theo.remote.History
import com.theo.remote.Player

// ---------------------------------------------------------------- look « BitChord »

/** Look « BitChord » : barre pleine largeur sans les noms, pochette bord à bord, tout en blanc. */
val chordOn: Boolean get() = Features.flags.value.look == "bitchord"

/** Le verre du look, selon ses réglages : liquide, dépoli, ou uni (« Réduire le flou dynamique »). */
@Composable
internal fun ChordGlass(b: Backdrop, shape: Shape, corner: Dp, modifier: Modifier = Modifier) {
    val f by Features.flags.collectAsState()
    val rim = Brush.verticalGradient(listOf(Color(0x40FFFFFF), Color(0x14FFFFFF)))
    Box(modifier) {
        when {
            f.chord.solid || f.eco -> Box(Modifier.matchParentSize().clip(shape).background(Color(0xFF1C1C1E)))
            f.liquidGlass && !f.chord.lightGlass && Build.VERSION.SDK_INT >= 33 -> {
                LiquidGlass(b, shape, corner, Modifier.matchParentSize(), blur = 9.dp, depth = 20.dp, refraction = 18.dp, chroma = 0.2f)
                Box(Modifier.matchParentSize().clip(shape).background(Color.Black.copy(alpha = 0.34f)))
            }
            else -> {
                BackdropBlur(b, shape, corner, Modifier.matchParentSize(), blur = 28.dp)
                Box(Modifier.matchParentSize().clip(shape).background(Color(0x9E1C1C20)))
            }
        }
        Box(Modifier.matchParentSize().border(1.dp, rim, shape))
    }
}

/** Un onglet de la barre du look (l'écran principal garde ses propres noms d'onglets). */
internal class ChordTab(val icon: ImageVector, val label: String, val active: Boolean, val onLong: () -> Unit, val onClick: () -> Unit)

/** La barre : une seule capsule sur toute la largeur, la recherche en dernier. */
@Composable
internal fun ChordNav(tabs: List<ChordTab>, backdrop: Backdrop) {
    val f by Features.flags.collectAsState()
    val haptic = rememberHaptic()
    val barH = if (f.tabLabels) 62.dp else 56.dp
    // ce que montre la barre (verre + onglets) : la loupe le grossit quand on glisse le doigt dessus
    val navLayer = rememberBackdrop()
    val tabsNow by rememberUpdatedState(tabs)
    BoxWithConstraints(
        // un peu plus haute : plus collée au bord de l'écran
        Modifier.fillMaxWidth().navigationBarsPadding().padding(start = 19.dp, end = 19.dp, bottom = 20.dp).height(barH),
    ) {
        val density = androidx.compose.ui.platform.LocalDensity.current
        val pad = 4.dp
        val itemW = (maxWidth - pad * 2) / tabs.size.coerceAtLeast(1)
        val itemPx = with(density) { itemW.toPx() }
        val padPx = with(density) { pad.toPx() }
        val index = tabs.indexOfFirst { it.active }.coerceAtLeast(0)
        val calm = f.chord.calm
        val lens = rememberNavLens()
        val itemPxNow by rememberUpdatedState(itemPx)
        val calmNow by rememberUpdatedState(calm)

        // la pastille de l'onglet choisi : elle s'étire comme une goutte quand elle change d'onglet
        val pillX = remember { androidx.compose.animation.core.Animatable(with(density) { (itemW * index).toPx() }) }
        var from by remember { mutableStateOf(pillX.value) }
        LaunchedEffect(index, itemPx) {
            val to = itemPx * index
            from = pillX.value
            if (calm) pillX.snapTo(to) else pillX.animateTo(to, spring(dampingRatio = 0.7f, stiffness = 300f))
        }
        val travel = run {
            val to = itemPx * index
            val span = kotlin.math.abs(to - from)
            if (span < 1f) 0f else (1f - kotlin.math.abs(to - pillX.value) / span).coerceIn(0f, 1f)
        }
        val stretch = if (calm) 0f else kotlin.math.sin(travel * Math.PI.toFloat())

        Box(
            Modifier.matchParentSize()
                .pointerInput(Unit) {
                    navLensGestures(
                        lens = lens, slots = { tabsNow.size }, slotPx = { itemPxNow }, startPx = { padPx }, calm = { calmNow },
                        onTick = { haptic() },
                        onLong = { i -> tabsNow.getOrNull(i)?.onLong?.invoke() },
                        onPick = { i -> tabsNow.getOrNull(i)?.let { t -> if (!t.active) haptic(); t.onClick() } },
                    )
                },
        ) {
            Box(Modifier.matchParentSize().clip(RoundPill)) {
                ChordGlass(backdrop, RoundPill, barH / 2, Modifier.matchParentSize())
                Box(Modifier.fillMaxSize().backdropSource(navLayer).padding(pad)) {
                    // pastille : cachée pendant que la loupe la remplace
                    Box(
                        Modifier.graphicsLayer {
                            translationX = pillX.value - itemPx * 0.25f * stretch
                            alpha = 1f - lens.shown.value
                        }.width(itemW * (1f + 0.5f * stretch)).fillMaxHeight()
                            .graphicsLayer { scaleY = 1f + 0.12f * stretch }
                            .clip(RoundPill).background(Color.White.copy(alpha = 0.15f + 0.08f * stretch)),
                    )
                    Row(Modifier.fillMaxSize()) {
                        tabs.forEach { t ->
                            val c by animateColorAsState(if (t.active) Color.White else Color.White.copy(alpha = 0.66f), tween(200), label = "chordTint")
                            Column(
                                Modifier.weight(1f).fillMaxHeight(),
                                horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                            ) {
                                Icon(t.icon, contentDescription = t.label, tint = c, modifier = Modifier.size(27.dp))
                                if (f.tabLabels) Text(t.label, color = c, fontSize = 10.sp, lineHeight = 12.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
                            }
                        }
                    }
                }
            }
        }
        // la loupe de verre qui suit le doigt (plus grande que la barre, elle déborde)
        NavLensView(lens, backdrop, navLayer, barH, calm)
    }
}

/** « Flou progressif » : ce qui défile se floute sous l'heure, et redevient net juste en dessous. */
@Composable
internal fun ChordTopBlur(backdrop: Backdrop) {
    val f by Features.flags.collectAsState()
    if (f.look != "bitchord" || !f.liquidGlass || !f.chord.topBlur || f.chord.solid || f.eco) return
    val h = WindowInsets.statusBars.asPaddingValues().calculateTopPadding() + 22.dp
    Box(
        Modifier.fillMaxWidth().height(h)
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                drawRect(Brush.verticalGradient(0.45f to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
            },
    ) { BackdropBlur(backdrop, RectangleShape, 0.dp, Modifier.matchParentSize(), blur = 16.dp) }
}

/** Dépasse des marges de la liste pour toucher les bords de l'écran. */
internal fun Modifier.bleed(side: Dp): Modifier = layout { m, c ->
    val e = side.roundToPx()
    val w = c.maxWidth + 2 * e
    val p = m.measure(c.copy(minWidth = w, maxWidth = w))
    layout(c.maxWidth, p.height) { p.place(-e, 0) }
}

/** Remonte l'élément de [by] et rend la place : pour les zones de toucher plus grandes que leur dessin. */
internal fun Modifier.pullUp(by: Dp): Modifier = layout { m, c ->
    val e = by.roundToPx()
    val p = m.measure(c)
    layout(p.width, (p.height - e).coerceAtLeast(0)) { p.place(0, -e) }
}

/** S'efface vers le bas (pochettes bord à bord). */
internal fun Modifier.fadeDown(from: Float): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(from to Color.Black, 1f to Color.Transparent), blendMode = BlendMode.DstIn)
    }

// ---------------------------------------------------------------- lecteur

@Composable
internal fun ChordPlayer(s: Player.State, onClose: () -> Unit) {
    val t = s.track
    val f by Features.flags.collectAsState()
    val ctx = LocalContext.current
    val openDetail = LocalOpenDetail.current
    val duration = t?.durationMs ?: 0L
    val colors = rememberCoverColors(t?.art)
    // « effets de fusion » : les textes discrets et les icônes prennent un peu la couleur de la pochette
    val soft = if (f.chord.noBlend) Color.White else lerp(Color.White, colors.a, 0.22f)
    val likes by History.likes.collectAsState()
    val liked = s.appLiked ?: (t != null && likes.contains(History.keyOf(t.title, t.artist)))
    var showQueue by remember { mutableStateOf(false) }
    var lyricsOpen by rememberSaveable { mutableStateOf(false) }
    var bigCover by remember { mutableStateOf(false) }
    val askQueue by PlayerUi.openQueue.collectAsState()
    LaunchedEffect(askQueue) { if (askQueue) { showQueue = true; PlayerUi.openQueue.value = false } }
    val fullArt = f.chord.fullArt && !lyricsOpen

    Box(Modifier.fillMaxSize().volumeByTwoFingers(f.playerGestures)) {
        if (fullArt) ChordArt(s, f, Modifier.fillMaxWidth()) { if (f.fullCover) bigCover = true }
        Column(Modifier.fillMaxSize().systemBarsPadding().padding(horizontal = 26.dp)) {
            // poignée : toucher ou glisser vers le bas pour fermer
            Box(
                Modifier.align(Alignment.CenterHorizontally).size(width = 100.dp, height = 44.dp).clip(RoundPill).bounceClick(onClick = onClose),
                contentAlignment = Alignment.Center,
            ) {
                Box(Modifier.size(width = 40.dp, height = 5.dp).clip(RoundPill).background(Color.White.copy(alpha = 0.75f)))
                Icon(HI.Down, contentDescription = "Réduire le lecteur", tint = Color.Transparent, modifier = Modifier.size(1.dp))
            }

            if (lyricsOpen) {
                // paroles : petite pochette en haut, le texte prend toute la place
                Spacer(Modifier.height(4.dp))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Cover(bitmap = t?.art, radius = 8.dp, modifier = Modifier.size(56.dp))
                    Spacer(Modifier.width(13.dp))
                    Column(Modifier.weight(1f)) {
                        Text(t?.title ?: "—", color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(t?.artist.orEmpty(), color = soft.copy(alpha = 0.78f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    ChordMore(t)
                }
                InlineLyrics(s, Modifier.weight(1f).fillMaxWidth(), fontSize = 29)
            } else {
                if (fullArt) Spacer(Modifier.weight(1f))
                // pochette un peu plus petite : lecture/pause et la rangée du bas ont de l'air
                else Box(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 22.dp, vertical = 10.dp), contentAlignment = Alignment.Center) {
                    SwipeableCover(s) { if (f.fullCover) bigCover = true }
                }
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(
                            t?.title ?: "—", color = Color.White, fontSize = 22.sp, lineHeight = 28.sp, fontWeight = FontWeight.Bold, letterSpacing = (-0.3).sp, maxLines = 1,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).diamondText(t?.title, t?.artist).marqueeIf(!f.chord.calm)
                                .bounceClick(pressedScale = 0.97f, onLongClick = { t?.let { TrackMenu.open(TrackMenu.Target(it.title, it.artist, it.art, album = it.album)) } }) {
                                    val ar = t?.artist.orEmpty(); val al = t?.album.orEmpty()
                                    if (al.isNotBlank()) openDetail(Detail.AlbumByName(al, ar))
                                    else if (ar.isNotBlank()) openDetail(Detail.ArtistByName(firstArtistOf(ar)))
                                },
                        )
                        Text(
                            t?.artist.orEmpty(), color = soft.copy(alpha = 0.78f), fontSize = 18.sp, lineHeight = 24.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.clip(RoundedCornerShape(6.dp)).bounceClick(pressedScale = 0.97f) {
                                val ar = t?.artist.orEmpty()
                                if (ar.isNotBlank()) openDetail(Detail.ArtistByName(firstArtistOf(ar)))
                            },
                        )
                    }
                    Spacer(Modifier.width(10.dp))
                    Box(
                        Modifier.size(44.dp).clip(RoundPill).background(Color.White.copy(alpha = 0.16f)).bounceClick(pressedScale = 0.85f) { t?.let { toggleHeart(s, it) } },
                        contentAlignment = Alignment.Center,
                    ) { Icon(if (liked) HI.Heart else HI.HeartOutline, contentDescription = if (liked) "Retirer des titres likés" else "Ajouter aux titres likés", tint = Color.White, modifier = Modifier.size(22.dp)) }
                    Spacer(Modifier.width(10.dp))
                    ChordMore(t)
                }
                t?.let { MasterclassPlate(it.title, it.artist, Modifier.padding(top = 10.dp)) }
                if (f.chord.lyricLine) {
                    Spacer(Modifier.height(16.dp))
                    LyricsPreview(s, { lyricsOpen = true }, maxLines = 1)
                }
            }

            Spacer(Modifier.height(8.dp))
            PlayerProgress(s, duration)
            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                BigButton(Icons.Rounded.FastRewind, "Précédent", 50.dp) { Player.previous() }
                PlayPauseButton(s.isPlaying, 64.dp)
                BigButton(Icons.Rounded.FastForward, "Suivant", 50.dp) { Player.next() }
            }
            Spacer(Modifier.height(18.dp))
            Row(Modifier.fillMaxWidth().padding(bottom = 16.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                ChordTool(HI.Lyrics, if (lyricsOpen) "Masquer les paroles" else "Paroles", soft, lyricsOpen) { lyricsOpen = !lyricsOpen }
                if (f.bass) BassButton()
                if (f.ratings) QuickRateStar(t?.title, t?.artist)
                ChordTool(Icons.Rounded.DirectionsCar, "Mode voiture", soft) { CarMode.open() }
                ChordTool(HI.Queue, "File d'attente", soft) { showQueue = !showQueue }
            }
        }
    }
    if (showQueue) QueueOverlay(s, onLyrics = { showQueue = false; lyricsOpen = true }) { showQueue = false }
    AnimatedVisibility(visible = bigCover, enter = fadeIn(tween(220)), exit = fadeOut(tween(200))) { BigCover(s) { bigCover = false } }
}

private fun firstArtistOf(a: String) = a.split(",", "&").first().trim()

/** La pochette bord à bord (carrée ou plus haute), fondue vers le bas ; glisser = changer de son. */
@Composable
private fun ChordArt(s: Player.State, f: Features.Flags, modifier: Modifier, onTap: () -> Unit) {
    val haptic = rememberHaptic(strong = true)
    val now = rememberUpdatedState(s)
    val flags = rememberUpdatedState(f)
    val tap = rememberUpdatedState(onTap)
    val t = s.track
    // pochette animée de l'album, si Spotify en a une
    val video by produceState<String?>(null, t?.title, t?.artist, f.chord.movingArt, f.eco) {
        value = null
        if (f.chord.movingArt && !f.eco && t != null) value = runCatching { com.theo.remote.VideoCovers.get(t.title, t.artist, t.album) }.getOrNull()
    }
    BoxWithConstraints(modifier) {
        // jamais plus haute que 62 % de l'écran : les boutons gardent leur place
        val h = (if (f.chord.tallArt) maxWidth * 4f / 3f else maxWidth * 1.08f).coerceAtMost(maxHeight * 0.62f)
        Box(
            Modifier.fillMaxWidth().height(h).fadeDown(0.62f)
                .pointerInput(Unit) {
                    var total = 0f
                    detectHorizontalDragGestures(onDragStart = { total = 0f }, onDragEnd = {
                        if (total < -120f) { haptic(); Player.next() } else if (total > 120f) { haptic(); Player.previous() }
                    }) { c, d -> c.consume(); total += d }
                }
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { tap.value() }, onDoubleTap = { at ->
                        val st = now.value
                        val tr = st.track ?: return@detectTapGestures
                        val side = at.x / size.width
                        if (flags.value.playerGestures && (side < 0.3f || side > 0.7f)) {
                            haptic()
                            val end = (tr.durationMs - 1500).coerceAtLeast(0)
                            Player.seekTo((st.livePosition() + if (side > 0.7f) 10_000 else -10_000).coerceIn(0, end))
                        } else if (flags.value.doubleTapLike) {
                            haptic()
                            if (!(st.appLiked ?: History.isLiked(tr.title, tr.artist))) toggleHeart(st, tr)
                        }
                    })
                },
        ) {
            Crossfade(t?.art, animationSpec = SongChange.spec(), label = "chordArt") { a ->
                if (a != null) Image(a.asImageBitmap(), contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
            video?.let { VideoCover(it, s.isPlaying, Modifier.fillMaxSize()) }
        }
    }
}

@Composable
private fun ChordMore(t: Player.Track?) {
    val ctx = LocalContext.current
    var menu by remember { mutableStateOf(false) }
    Box {
        Box(
            Modifier.size(44.dp).clip(RoundPill).background(Color.White.copy(alpha = 0.16f)).bounceClick { menu = true },
            contentAlignment = Alignment.Center,
        ) { Icon(HI.More, contentDescription = "Plus d'options", tint = Color.White, modifier = Modifier.size(22.dp)) }
        DropdownMenu(expanded = menu, onDismissRequest = { menu = false }, shape = RoundedCornerShape(18.dp), containerColor = Color(0xFF1C1C1E)) {
            PlayerMoreMenu(t, ctx) { menu = false }
        }
    }
}

@Composable
private fun ChordTool(icon: ImageVector, label: String, tint: Color, active: Boolean = false, onClick: () -> Unit) {
    val haptic = rememberHaptic()
    Box(
        Modifier.size(48.dp).clip(RoundPill).background(if (active) Color.White else Color.Transparent).bounceClick(pressedScale = 0.9f) { haptic(); onClick() },
        contentAlignment = Alignment.Center,
    ) { Icon(icon, contentDescription = label, tint = if (active) Color.Black else tint, modifier = Modifier.size(25.dp)) }
}

/** Deux doigts vers le haut ou le bas : le volume (même geste que dans l'autre lecteur). */
@Composable
private fun Modifier.volumeByTwoFingers(on: Boolean): Modifier {
    val ctx = LocalContext.current
    val audio = remember { ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager }
    val enabled = rememberUpdatedState(on)
    val haptic = rememberHaptic()
    return this.pointerInput(Unit) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
            val max = audio.getStreamMaxVolume(AudioManager.STREAM_MUSIC).coerceAtLeast(1)
            var startVol = -1f
            var startY = 0f
            var last = -1
            do {
                val e = awaitPointerEvent(PointerEventPass.Initial)
                val down = e.changes.filter { it.pressed }
                if (enabled.value && down.size >= 2) {
                    val y = down.map { it.position.y }.average().toFloat()
                    if (startVol < 0f) { startVol = audio.getStreamVolume(AudioManager.STREAM_MUSIC).toFloat() / max; startY = y }
                    val step = kotlin.math.round((startVol + (startY - y) / (size.height * 0.5f)).coerceIn(0f, 1f) * max).toInt()
                    if (step != last) {
                        if (last >= 0) haptic()
                        last = step
                        audio.setStreamVolume(AudioManager.STREAM_MUSIC, step, AudioManager.FLAG_SHOW_UI)
                    }
                    e.changes.forEach { it.consume() }
                }
            } while (e.changes.any { it.pressed })
        }
    }
}

// ---------------------------------------------------------------- bibliothèque

/** Une ligne de la Bibliothèque : icône, nom, chevron. */
@Composable
internal fun ChordLibRow(icon: ImageVector, label: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().height(52.dp).clip(RoundedCornerShape(10.dp)).bounceClick(pressedScale = 0.98f, onClick = onClick),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(24.dp))
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f).fillMaxHeight()) {
            Row(Modifier.weight(1f).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(label, color = Color.White, fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
                Icon(HI.Chevron, contentDescription = null, tint = Color(0xFF77777E), modifier = Modifier.size(18.dp))
            }
            Box(Modifier.fillMaxWidth().height(1.dp).background(Color(0xFF242427)))
        }
    }
}
