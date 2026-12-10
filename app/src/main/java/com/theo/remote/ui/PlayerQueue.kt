package com.theo.remote.ui

import com.theo.remote.toggleShuffle
import com.theo.remote.spCycleRepeat
import com.theo.remote.moveInContext
import com.theo.remote.removeFromContext
import com.theo.remote.takeOverSpotifyQueue

import com.theo.remote.clearQueue
import com.theo.remote.moveInQueue
import com.theo.remote.removeFromQueue
import com.theo.remote.replaceQueue
import com.theo.remote.skipToQueueItem

import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectDragGesturesAfterLongPress
import androidx.compose.animation.core.animateFloat
import androidx.compose.ui.zIndex
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.ViewAgenda
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.DragHandle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.launch
import kotlin.math.abs
import android.content.Context
import android.media.AudioManager
import androidx.compose.foundation.background
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.ContentCut
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.automirrored.rounded.VolumeDown
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.ChatBubbleOutline
import androidx.compose.material.icons.rounded.FastForward
import androidx.compose.material.icons.rounded.FastRewind
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.theo.remote.History
import com.theo.remote.Player
import kotlinx.coroutines.delay

// File d'attente du lecteur : la liste « À suivre », réorganisable et glissable.

@Composable
internal fun QueueOverlay(s: Player.State, onLyrics: (() -> Unit)? = null, onClose: () -> Unit) {
    val upNext by Player.upNext.collectAsState()
    val ctxQueue by Player.context.collectAsState()
    val mixUp by com.theo.remote.MixQueue.upcoming.collectAsState()
    var visible by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    val scrim by animateFloatAsState(if (visible) 0.45f else 0f, tween(250), label = "scrim")
    // refonte : feuille sombre translucide, le lecteur (pochette floutée) se devine derrière
    val refonteQ = com.theo.remote.Features.flags.collectAsState().value.refonte
    val qBg = SheetBg
    fun close() { visible = false }
    LaunchedEffect(visible) { if (!visible) { delay(200); onClose() } }

    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = scrim)).clickable(indication = null, interactionSource = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }) { close() })
        AnimatedVisibility(
            visible = visible,
            enter = slideInVertically(spring(dampingRatio = 0.86f, stiffness = 340f)) { it },
            exit = slideOutVertically(tween(240)) { it },
            modifier = Modifier.align(Alignment.BottomCenter),
        ) {
            val shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp)
            SwipeDismissible(onDismiss = { close() }) {
                Box(Modifier.fillMaxWidth().fillMaxHeight(if (refonteQ) 0.74f else 0.68f).clip(shape).background(qBg)) {
                // refonte : la pochette floutée, bien assombrie (le lecteur derrière ne se voit plus à travers)
                if (refonteQ) {
                    BlurredCover(s.track?.art, Modifier.matchParentSize())
                    Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.66f)))
                    Box(Modifier.matchParentSize().background(Color.White.copy(alpha = 0.03f)))
                }
                Column(
                    Modifier
                        .fillMaxSize()
                        .navigationBarsPadding()
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                ) {
                    Box(Modifier.align(Alignment.CenterHorizontally).size(width = 44.dp, height = 5.dp).clip(RoundPill).background(Color.White.copy(alpha = 0.35f)))
                    Spacer(Modifier.height(20.dp))
                    val qf0 by com.theo.remote.Features.flags.collectAsState()
                    // façon Spotify : toujours en liste
                    val qf = qf0.copy(queueCovers = false)
                    Text("File d'attente", color = Txt, fontSize = if (refonteQ) 24.sp else 28.sp, fontWeight = if (refonteQ) FontWeight.Bold else FontWeight.Black, letterSpacing = (-0.4).sp)
                    Spacer(Modifier.height(6.dp))
                    val qctx0 = LocalContext.current
                    val plId by NowPlaylist.id.collectAsState()
                    val dj by com.theo.remote.DjHush.state.collectAsState()
                    val plName = remember(plId, dj.on) {
                        when {
                            dj.on -> "DJ Hush"
                            plId == DIAMONDS_ID -> "MASTERCLASS"
                            plId != null -> PlaylistStore.list.value?.firstOrNull { it.id == plId }?.name ?: "Ta playlist"
                            else -> "Lecture en cours"
                        }
                    }
                    var out by remember { mutableStateOf(outputLabel(qctx0)) }
                    LaunchedEffect(Unit) { while (true) { delay(3000); out = outputLabel(qctx0) } }
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        // le nom de la playlist garde sa place ; c'est le nom des écouteurs qui se raccourcit si besoin
                        Text(plName, color = Txt2, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        Text("  ·  ", color = Txt3, fontSize = 15.sp)
                        Icon(out.second, contentDescription = null, tint = Ok, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(5.dp))
                        Text(out.first, color = Ok, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    }
                    Spacer(Modifier.height(12.dp))
                    // pochettes des sons de la file Spotify : donnée par Spotify, sinon retrouvée dans la playlist en cours ou ton historique
                    val nowPl by NowPlaylist.id.collectAsState()
                    val heard by com.theo.remote.History.entries.collectAsState()
                    val coverOf = remember(nowPl, heard) {
                        val m = HashMap<String, String>()
                        heard.forEach { e -> e.coverUrl?.let { m[com.theo.remote.QueueLogic.norm(e.title)] = it } }
                        nowPl?.let { PlaylistFull.inMemory(it) }?.forEach { r -> r.coverUrl?.let { c -> m[com.theo.remote.QueueLogic.norm(r.title)] = c; m[com.theo.remote.QueueLogic.norm(r.fullTitle)] = c } }
                        m
                    }
                    fun spotifyCover(q: com.theo.remote.Player.QueueEntry): String? = q.icon ?: coverOf[com.theo.remote.QueueLogic.norm(q.title)]
                    // la file Spotify à partir du son d'après celui en cours
                    val activeIdx = s.queue.indexOfFirst { it.id == s.activeQueueId }
                    val spotifyAhead = s.queue.drop(activeIdx + 1)
                    val nextFromSpotify = upNext.isEmpty() && mixUp.isEmpty() && ctxQueue.isEmpty()
                    // le prochain son, mis en avant en grand
                    val nextUp: Triple<String, String, String?>? = upNext.firstOrNull()?.let { Triple(it.fullTitle, it.artistLine, it.coverUrl) }
                        ?: when (val e = mixUp.firstOrNull()) {
                            is com.theo.remote.LocalMusic.Entry.T -> Triple(e.r.fullTitle, e.r.artistLine, e.r.coverUrl)
                            is com.theo.remote.LocalMusic.Entry.L -> Triple(e.t.title, e.t.artist, null)
                            null -> ctxQueue.firstOrNull()?.let { Triple(it.title, it.artist, null) }
                                ?: spotifyAhead.firstOrNull()?.let { Triple(it.title, it.subtitle, spotifyCover(it)) }
                        }
                    // le son en cours : titre en couleur, bouton lecture rond à droite
                    s.track?.let { cur ->
                        Row(Modifier.fillMaxWidth().height(UpNextRowH), verticalAlignment = Alignment.CenterVertically) {
                            Cover(bitmap = cur.art, radius = 8.dp, modifier = Modifier.size(QCover).diamondFrame(cur.title, cur.artist, 8.dp, glint = true))
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(cur.title, color = Ok, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.diamondText(cur.title, cur.artist))
                                if (cur.artist.isNotBlank()) Text(cur.artist, color = Txt2, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            }
                            Spacer(Modifier.width(8.dp))
                            Box(
                                Modifier.size(46.dp).clip(RoundPill).background(Color.White).bounceClick(pressedScale = 0.88f) { Player.playPause() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(if (s.isPlaying) HI.Pause else HI.Play, contentDescription = if (s.isPlaying) "Pause" else "Lecture", tint = Color.Black, modifier = Modifier.size(24.dp))
                            }
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    // toute la file défile d'un bloc (À suivre + la suite)
                    val scroll = androidx.compose.foundation.rememberScrollState()
                    DismissWhenAtTop(scroll)
                    Column(Modifier.weight(1f).fadeEdges(scroll).verticalScroll(scroll)) {
                    if (upNext.isNotEmpty()) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(Modifier.weight(1f)) { QueueHeader("Suivant dans la file", null) }
                            var confirm by remember { mutableStateOf(false) }
                            LaunchedEffect(confirm) { if (confirm) { delay(3000); confirm = false } }
                            Text(
                                if (confirm) "Sûr ?" else "Effacer", color = Txt2, fontSize = 15.sp, fontWeight = FontWeight.Bold,
                                modifier = Modifier.clip(RoundPill).bounceClick { if (confirm) { Player.clearQueue(); confirm = false } else confirm = true }.padding(horizontal = 8.dp, vertical = 6.dp),
                            )
                        }
                        Spacer(Modifier.height(if (qf.queueCovers) 10.dp else 4.dp))
                        if (qf.queueCovers) CoverQueueGrid(upNext) else ReorderableUpNext(upNext)
                        val after = if (mixUp.isNotEmpty()) mixUp.size else if (ctxQueue.isNotEmpty()) ctxQueue.size else spotifyAhead.size
                        if (after > 0) {
                            Spacer(Modifier.height(14.dp))
                            FromHeader(s.shuffle, plName)
                            Spacer(Modifier.height(if (qf.queueCovers) 10.dp else 4.dp))
                        }
                    }
                    if (mixUp.isNotEmpty()) {
                        // playlist lancée par Hush : on montre la vraie suite de la playlist (pas la file interne de Spotify)
                        if (upNext.isEmpty()) {
                            FromHeader(s.shuffle, plName)
                            Spacer(Modifier.height(4.dp))
                        }
                        if (qf.queueCovers) CoverStaticGrid(mixUp.map { e ->
                            when (e) {
                                is com.theo.remote.LocalMusic.Entry.L -> Triple(e.t.title, e.t.artist, null)
                                is com.theo.remote.LocalMusic.Entry.T -> Triple(e.r.fullTitle, e.r.artistLine, e.r.coverUrl)
                            }
                        }) { i -> com.theo.remote.MixQueue.jumpTo(i) } else {
                        // clé stable (pas la place) : une ligne déplacée garde son état, sans saut
                        val seen = HashMap<String, Int>()
                        ReorderableRows(
                            mixUp.map { e ->
                                val id = when (e) { is com.theo.remote.LocalMusic.Entry.T -> e.r.id; is com.theo.remote.LocalMusic.Entry.L -> "l" + e.t.id }
                                val n = seen.merge(id, 1, Int::plus) ?: 1
                                when (e) {
                                    is com.theo.remote.LocalMusic.Entry.T -> QRow("$id#$n", e.r.fullTitle, e.r.artistLine, e.r.coverUrl, e.r)
                                    is com.theo.remote.LocalMusic.Entry.L -> QRow("$id#$n", e.t.title, "${e.t.artist} · fichier local", e.t.art?.let { java.io.File(it) })
                                }
                            },
                            onMove = { f, t -> com.theo.remote.MixQueue.move(f, t) },
                            onRemove = { k ->
                                val snap = com.theo.remote.MixQueue.snapshot()
                                com.theo.remote.MixQueue.removeAt(k)
                                Player.offerUndo("Retiré de la suite", "mixRemove") { com.theo.remote.MixQueue.restore(snap) }
                            },
                            onTap = { k -> com.theo.remote.MixQueue.jumpTo(k) },
                        )
                        }
                    } else if (ctxQueue.isNotEmpty()) {
                        // ce que tu écoutais avant que la file passe devant : Hush le reprend ensuite
                        if (upNext.isEmpty()) {
                            FromHeader(s.shuffle, plName)
                            Spacer(Modifier.height(4.dp))
                        }
                        // ta lecture reprise par Hush : se réordonne et se retire comme le reste
                        val seenC = HashMap<String, Int>()
                        ReorderableRows(
                            ctxQueue.map { c ->
                                val k = c.title + "|" + c.artist
                                val n = seenC.merge(k, 1, Int::plus) ?: 1
                                QRow("c$k#$n", c.title, c.artist, coverOf[com.theo.remote.QueueLogic.norm(c.title)])
                            },
                            onMove = { f, t -> Player.moveInContext(f, t) },
                            onRemove = { k -> Player.removeFromContext(k) },
                            onTap = null,
                        )
                    } else if (s.queue.isEmpty()) {
                        Text(
                            "Plus rien de prévu après ce son : Hush enchaînera tout seul sur des sons similaires, la musique ne s'arrête jamais.",
                            color = Txt2, fontSize = 13.sp, lineHeight = 20.sp,
                        )
                        Spacer(Modifier.height(20.dp))
                    } else {
                        // le premier est déjà en grand au-dessus : la liste commence au suivant
                        val rest = spotifyAhead
                        if (upNext.isEmpty() && rest.isNotEmpty()) {
                            FromHeader(s.shuffle, plName)
                            Spacer(Modifier.height(if (qf.queueCovers) 10.dp else 4.dp))
                        }
                        if (qf.queueCovers) CoverStaticGrid(rest.map { Triple(it.title, it.subtitle, spotifyCover(it)) }) { i -> rest.getOrNull(i)?.let { Player.skipToQueueItem(it.id) } }
                        else {
                            // la file de Spotify : la toucher (déplacer, retirer) fait passer la suite à Hush,
                            // sinon Spotify enchaîne lui-même (suivant instantané)
                            ReorderableRows(
                                rest.map { q -> QRow("t" + q.id, q.title, q.subtitle, spotifyCover(q)) },
                                onMove = { f, t -> Player.takeOverSpotifyQueue(rest); Player.moveInContext(f, t) },
                                onRemove = { k -> Player.takeOverSpotifyQueue(rest); Player.removeFromContext(k) },
                                onTap = { k -> rest.getOrNull(k)?.let { Player.skipToQueueItem(it.id) } },
                            )
                        }
                    }
                    Spacer(Modifier.height(20.dp))
                    } // fin de la zone qui défile
                // en bas, sous la liste (plus par-dessus) : aléatoire, boucle, +10
                Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 4.dp), contentAlignment = Alignment.Center) {
                    val on = s.shuffle
                    val qctx = LocalContext.current
                    val qscope = rememberCoroutineScope()
                    var filling by remember { mutableStateOf(false) }
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        QueueBigButton(HI.Shuffle, "Aléatoire", if (on) Ok else Txt, Modifier.weight(if (refonteQ) 1f else 1.6f), active = on) { Player.toggleShuffle() }
                        // refonte : « en boucle » à côté de l'aléatoire
                        if (refonteQ) {
                            val rep by com.theo.remote.RepeatState.mode.collectAsState()
                            QueueBigButton(HI.Repeat, when (rep) { "context" -> "Boucle"; "track" -> "Ce son"; else -> "Boucle" }, if (rep == "off") Txt else Ok, Modifier.weight(1f), active = rep != "off") { Player.spCycleRepeat() }
                        }
                        // +10 : dix sons proches de celui en cours, tirés de tes favoris
                        QueueBigButton(HI.Add, if (filling) "…" else "+10", Txt, Modifier.weight(if (refonteQ) 1f else 0.9f)) {
                            val cur = s.track ?: return@QueueBigButton
                            if (filling) return@QueueBigButton
                            filling = true
                            qscope.launch {
                                val ex = upNext.map { it.id }.toSet()
                                // rapide d'abord (catalogue Spotify), sinon tes favoris comme avant
                                val got = runCatching {
                                    kotlinx.coroutines.withTimeoutOrNull(6_000) { InstantPlaylist.quickSimilar(cur.title, cur.artist, ex) }
                                }.getOrNull().orEmpty().ifEmpty {
                                    runCatching { InstantPlaylist.similar(qctx, cur.title, cur.artist, ex) }.getOrDefault(emptyList())
                                }
                                if (got.isNotEmpty()) Player.replaceQueue(Player.upNext.value + got)
                                Player.showToast(if (got.isEmpty()) "Rien de proche trouvé" else "${got.size} sons ajoutés à la file")
                                filling = false
                            }
                        }
                    }
                }
                }
                }
            }
        }
    }
}

/** Le haut et le bas d'une zone qui défile s'estompent (seulement s'il reste quelque chose à voir). */
private fun Modifier.fadeEdges(scroll: androidx.compose.foundation.ScrollState, top: Dp = 18.dp, bottom: Dp = 28.dp): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        val h = size.height
        if (h <= 0f) return@drawWithContent
        val t = if (scroll.value > 0) (top.toPx() / h).coerceAtMost(0.3f) else 0f
        val b = if (scroll.canScrollForward) (bottom.toPx() / h).coerceAtMost(0.3f) else 0f
        if (t == 0f && b == 0f) return@drawWithContent
        drawRect(
            androidx.compose.ui.graphics.Brush.verticalGradient(
                0f to (if (t > 0f) Color.Transparent else Color.Black), t to Color.Black,
                (1f - b) to Color.Black, 1f to (if (b > 0f) Color.Transparent else Color.Black),
            ),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }


// ---------------------------------------------------------------- file en grandes pochettes

/**
 * « À suivre » en grandes pochettes (3 par ligne) : on maintient une pochette puis on la fait glisser
 * à sa nouvelle place, les autres se poussent ; la petite croix la retire de la file.
 */
@Composable
private fun CoverQueueGrid(list: List<com.theo.remote.MusicApi.Result>) {
    val haptic = rememberHaptic()
    val gate = LocalDismissGate.current
    val density = androidx.compose.ui.platform.LocalDensity.current
    androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxWidth()) {
        val cols = 3
        val gap = 10.dp
        val cw = (maxWidth - gap * (cols - 1)) / cols
        val ch = cw + 42.dp
        val cwPx = with(density) { cw.toPx() }
        val chPx = with(density) { ch.toPx() }
        val gapPx = with(density) { gap.toPx() }
        var dragFrom by remember { mutableIntStateOf(-1) }
        var drag by remember { mutableStateOf(androidx.compose.ui.geometry.Offset.Zero) }
        fun baseX(i: Int) = (i % cols) * (cwPx + gapPx)
        fun baseY(i: Int) = (i / cols) * (chPx + gapPx)
        fun targetOf(from: Int, d: androidx.compose.ui.geometry.Offset): Int {
            if (from < 0) return -1
            val x = baseX(from) + d.x + cwPx / 2
            val y = baseY(from) + d.y + chPx / 2
            val c = (x / (cwPx + gapPx)).toInt().coerceIn(0, cols - 1)
            val r = (y / (chPx + gapPx)).toInt().coerceAtLeast(0)
            return (r * cols + c).coerceIn(0, list.lastIndex)
        }
        val target = targetOf(dragFrom, drag)
        val rows = (list.size + cols - 1) / cols
        Box(Modifier.fillMaxWidth().height(ch * rows + gap * (rows - 1).coerceAtLeast(0))) {
            list.forEachIndexed { i, r ->
                androidx.compose.runtime.key(r.id, i) {
                    // place affichée : les autres pochettes se poussent pendant qu'on en déplace une
                    val vis = when {
                        dragFrom < 0 || i == dragFrom -> i
                        i in (dragFrom + 1)..target -> i - 1
                        i in target until dragFrom -> i + 1
                        else -> i
                    }
                    val tx by animateFloatAsState(baseX(vis), spring(dampingRatio = 0.8f, stiffness = 500f), label = "qx")
                    val ty by animateFloatAsState(baseY(vis), spring(dampingRatio = 0.8f, stiffness = 500f), label = "qy")
                    val dragging = i == dragFrom
                    Column(
                        Modifier.width(cw)
                            .zIndex(if (dragging) 2f else 0f)
                            .graphicsLayer {
                                translationX = if (dragging) baseX(i) + drag.x else tx
                                translationY = if (dragging) baseY(i) + drag.y else ty
                                val sc = if (dragging) 1.08f else 1f
                                scaleX = sc; scaleY = sc
                            }
                            .pointerInput(list.size, i) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { dragFrom = i; drag = androidx.compose.ui.geometry.Offset.Zero; haptic(); gate?.let { it.blocked++ } },
                                    onDragEnd = {
                                        val to = targetOf(dragFrom, drag)
                                        if (to >= 0 && to != dragFrom && dragFrom >= 0) { Player.moveInQueue(dragFrom, to); haptic() }
                                        dragFrom = -1; drag = androidx.compose.ui.geometry.Offset.Zero
                                        gate?.let { it.blocked-- }
                                    },
                                    onDragCancel = { dragFrom = -1; drag = androidx.compose.ui.geometry.Offset.Zero; gate?.let { it.blocked-- } },
                                ) { c, d -> c.consume(); drag += d }
                            },
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Box(Modifier.fillMaxWidth().aspectRatio(1f).shadow(if (dragging) 18.dp else 6.dp, Rounded(14))) {
                            Cover(model = r.coverUrl, radius = 14.dp, modifier = Modifier.fillMaxSize())
                            // numéro dans la file
                            Box(
                                Modifier.align(Alignment.TopStart).padding(6.dp).size(24.dp).clip(PillShape).background(Color.Black.copy(alpha = 0.6f)),
                                contentAlignment = Alignment.Center,
                            ) { Text("${vis + 1}", color = Color.White, fontSize = 12.sp, fontWeight = FontWeight.Black) }
                            // retirer de la file
                            Box(
                                Modifier.align(Alignment.TopEnd).padding(4.dp).size(30.dp).clip(PillShape)
                                    .bounceClick { Player.removeFromQueue(i); haptic() },
                                contentAlignment = Alignment.Center,
                            ) {
                                Box(Modifier.size(22.dp).clip(PillShape).background(Color.Black.copy(alpha = 0.6f)), contentAlignment = Alignment.Center) {
                                    Icon(HI.Close, contentDescription = "Retirer de la file", tint = Color.White, modifier = Modifier.size(14.dp))
                                }
                            }
                        }
                        Text(r.fullTitle, color = Txt, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(r.artistLine, color = Txt2, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
    }
}

/** La suite d'une playlist en pochettes (on touche pour y aller). */
@Composable
private fun CoverStaticGrid(items: List<Triple<String, String, String?>>, onTap: (Int) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        items.chunked(3).forEachIndexed { row, chunk ->
            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                chunk.forEachIndexed { k, (t, a, c) ->
                    val idx = row * 3 + k
                    Column(Modifier.weight(1f).bounceClick(pressedScale = 0.95f) { onTap(idx) }, verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Cover(model = c, radius = 14.dp, modifier = Modifier.fillMaxWidth().aspectRatio(1f))
                        Text(t, color = Txt, fontSize = 13.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        if (a.isNotBlank()) Text(a, color = Txt2, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
                repeat(3 - chunk.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}

// ---------------------------------------------------------------- file « À suivre » réorganisable

private val UpNextRowH = 76.dp
private val QCover = 60.dp
private val SheetBg = Color.Black

/**
 * File « À suivre » : on déplace un son en tirant la poignée ≡,
 * et on le retire en le glissant vers la gauche ou la droite.
 */
@Composable
private fun ReorderableUpNext(list: List<com.theo.remote.MusicApi.Result>) {
    ReorderableRows(
        list.map { QRow(it.id, it.fullTitle, it.artistLine, it.coverUrl, it) },
        onMove = { f, t -> Player.moveInQueue(f, t) },
        onRemove = { i -> Player.removeFromQueue(i) },
        onTap = null,
    )
}

/** Une ligne de la file (son de « À suivre » ou de la suite). */
internal data class QRow(val key: Any, val title: String, val artist: String, val cover: Any?, val result: com.theo.remote.MusicApi.Result? = null)

/**
 * Liste qu'on réordonne au doigt : maintiens un son (n'importe où sur la ligne, ou la poignée ≡)
 * puis glisse-le à sa place ; glisse-le sur le côté pour le retirer.
 */
@Composable
private fun ReorderableRows(list: List<QRow>, onMove: (Int, Int) -> Unit, onRemove: (Int) -> Unit, onTap: ((Int) -> Unit)?) {
    val density = androidx.compose.ui.platform.LocalDensity.current
    // hauteur réelle d'une ligne, marges comprises (sinon la place visée dérivait au fil du glisser)
    val rowPx = with(density) { (UpNextRowH + 4.dp).toPx() }
    val gate = LocalDismissGate.current
    val haptic = rememberHaptic()
    var dragFrom by remember { mutableIntStateOf(-1) }
    var dragY by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val target = if (dragFrom < 0) -1 else (dragFrom + kotlin.math.round(dragY / rowPx).toInt()).coerceIn(0, list.lastIndex)

    // un doigt posé sur un son bloque la fermeture de la fenêtre dès le départ (avant même de bouger) :
    // déplacer un son vers le bas ne fait plus descendre la file
    Column(
        Modifier.pointerInput(gate) {
            awaitEachGesture {
                awaitFirstDown(requireUnconsumed = false, pass = androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                gate?.let { it.blocked++ }
                try {
                    do {
                        val ev = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                    } while (ev.changes.any { it.pressed })
                } finally {
                    gate?.let { it.blocked-- }
                }
            }
        },
    ) {
        list.forEachIndexed { i, r ->
            androidx.compose.runtime.key(r.key) {
                // décalage des autres lignes pendant qu'on en déplace une
                val shift = when {
                    dragFrom < 0 || i == dragFrom -> 0f
                    i in (dragFrom + 1)..target -> -rowPx
                    i in target until dragFrom -> rowPx
                    else -> 0f
                }
                val shiftAnim = remember { Animatable(0f) }
                LaunchedEffect(shift, dragFrom) {
                    if (dragFrom < 0) shiftAnim.snapTo(0f) else shiftAnim.animateTo(shift, spring(dampingRatio = 0.85f, stiffness = 700f))
                }
                val dragging = i == dragFrom
                SwipeAwayRow(
                    onRemove = { onRemove(i) },
                    modifier = Modifier
                        .zIndex(if (dragging) 1f else 0f)
                        .graphicsLayer {
                            // au lâcher, la liste est déjà dans le nouvel ordre : on ne rejoue pas le décalage
                            translationY = if (dragging) dragY else if (dragFrom < 0) 0f else shiftAnim.value
                            // le son qu'on déplace se soulève : plus grand, ombre portée
                            val sc = if (dragging) 1.06f else 1f
                            scaleX = sc; scaleY = sc
                            shadowElevation = if (dragging) 36f else 0f
                            shape = Rounded(14)
                            clip = false
                        },
                ) {
                    Row(
                        Modifier.fillMaxWidth().height(UpNextRowH)
                            .clip(RoundedCornerShape(12.dp))
                            // refonte : pas de bloc noir derrière chaque son (la pochette n'est plus rognée par ses coins)
                            .background(if (dragging) Color(0xFF3A3A3A) else if (com.theo.remote.Features.flags.value.refonte) Color.Transparent else SheetBg)
                            .diamondFrame(r.result?.title, r.result?.artistLine, 12.dp, row = true)
                            // maintenir n'importe où sur la ligne puis glisser : on déplace le son
                            .pointerInput(list.size, i) {
                                detectDragGesturesAfterLongPress(
                                    onDragStart = { dragFrom = i; dragY = 0f; haptic(); gate?.let { it.blocked++ } },
                                    onDragEnd = {
                                        val to = (dragFrom + kotlin.math.round(dragY / rowPx).toInt()).coerceIn(0, list.lastIndex)
                                        if (to != dragFrom && dragFrom >= 0) { onMove(dragFrom, to); haptic() }
                                        dragFrom = -1; dragY = 0f
                                        gate?.let { it.blocked-- }
                                    },
                                    onDragCancel = { dragFrom = -1; dragY = 0f; gate?.let { it.blocked-- } },
                                ) { c, d -> c.consume(); dragY += d.y }
                            }
                            .then(if (onTap != null) Modifier.bounceClick(pressedScale = 0.98f) { onTap(i) } else Modifier)
                            .padding(end = 0.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Cover(model = r.cover, radius = 8.dp, modifier = Modifier.size(QCover).shadow(if (dragging) 10.dp else 0.dp, RoundedCornerShape(8.dp)))
                        Spacer(Modifier.width(16.dp))
                        Column(Modifier.weight(1f)) {
                            Text(r.title, color = Txt, fontSize = 18.sp, fontWeight = FontWeight.Medium, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.diamondText(r.result?.title, r.result?.artistLine))
                            if (r.artist.isNotBlank()) Text(r.artist, color = Txt2, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                        r.result?.let { RatingBadge(it.title, it.artistLine) }
                        // poignée : on la tient et on déplace
                        Box(
                            Modifier.size(44.dp).pointerInput(list.size, i) {
                                awaitEachGesture {
                                    val down = awaitFirstDown(requireUnconsumed = false)
                                    gate?.let { it.blocked++ } // la fenêtre ne se ferme pas pendant qu'on déplace
                                    dragFrom = i
                                    dragY = 0f
                                    haptic()
                                    try {
                                        while (true) {
                                            val ev = awaitPointerEvent()
                                            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
                                            if (!ch.pressed) break
                                            dragY += ch.position.y - ch.previousPosition.y
                                            ch.consume()
                                        }
                                    } finally {
                                        val to = (dragFrom + kotlin.math.round(dragY / rowPx).toInt()).coerceIn(0, list.lastIndex)
                                        if (to != dragFrom && dragFrom >= 0) { onMove(dragFrom, to); haptic() }
                                        dragFrom = -1
                                        dragY = 0f
                                        gate?.let { it.blocked-- }
                                    }
                                }
                            },
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(HI.Drag, contentDescription = "Déplacer", tint = Txt3, modifier = Modifier.size(26.dp))
                        }
                    }
                }
            }
        }
    }
}

/** Gros bouton du bas de la file (icône au-dessus du texte). */
@Composable
private fun QueueBigButton(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, tint: Color, modifier: Modifier = Modifier, active: Boolean = false, onClick: () -> Unit) {
    val bg by animateColorAsState(if (active) Ok.copy(alpha = 0.16f) else Color.White.copy(alpha = 0.09f), tween(200), label = "qbtn")
    Column(
        modifier.height(78.dp).clip(Rounded(16)).background(bg)
            .bounceClick(pressedScale = 0.96f, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(28.dp))
        Spacer(Modifier.height(5.dp))
        Text(label, color = tint, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** « Lecture aléatoire à partir de : » (ou « Lecture à partir de : ») suivi de la playlist. */
@Composable
private fun FromHeader(shuffle: Boolean, from: String) {
    Row(Modifier.padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        if (shuffle) {
            Icon(HI.Shuffle, contentDescription = null, tint = Txt2, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
        }
        val generic = from == "Lecture en cours"
        Text(
            androidx.compose.ui.text.buildAnnotatedString {
                append(when {
                    generic && shuffle -> "Ensuite, en aléatoire"
                    generic -> "Ensuite"
                    shuffle -> "Aléatoire depuis "
                    else -> "Depuis "
                })
                if (!generic) {
                    pushStyle(androidx.compose.ui.text.SpanStyle(color = Txt, fontWeight = FontWeight.Bold))
                    append(from)
                    pop()
                }
            },
            color = Txt2, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Titre discret d'une partie de la file, avec le nombre de sons. */
@Composable
private fun QueueHeader(title: String, count: Int?) {
    Text(
        title + if (count != null && count > 0) " · $count" else "",
        color = Txt, fontSize = 17.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis,
    )
}

/** Ligne qu'on fait glisser sur le côté pour la retirer (fond rouge + corbeille). */
@Composable
private fun SwipeAwayRow(onRemove: () -> Unit, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    val currentRemove by androidx.compose.runtime.rememberUpdatedState(onRemove)
    val offset = remember { Animatable(0f) }
    var width by remember { mutableIntStateOf(1) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val haptic = rememberHaptic(strong = true)
    val reveal = (kotlin.math.abs(offset.value) / (width * 0.35f)).coerceIn(0f, 1f)
    Box(
        modifier.fillMaxWidth().padding(vertical = 2.dp).onSizeChanged { width = it.width.coerceAtLeast(1) },
    ) {
        if (offset.value != 0f) Box(
            Modifier.matchParentSize().clip(RoundedCornerShape(12.dp)).background(Ko.copy(alpha = 0.2f + 0.65f * reveal)),
            contentAlignment = if (offset.value > 0) Alignment.CenterStart else Alignment.CenterEnd,
        ) {
            Icon(
                HI.Delete, contentDescription = null, tint = Txt,
                modifier = Modifier.padding(horizontal = 20.dp).size(22.dp).graphicsLayer { scaleX = 0.7f + 0.3f * reveal; scaleY = 0.7f + 0.3f * reveal },
            )
        }
        Box(
            Modifier
                .graphicsLayer { translationX = offset.value }
                .pointerInput(Unit) {
                    // (onRemove relu à chaque fois : après un déplacement, la ligne n'a plus le même numéro)
                    detectHorizontalDragGestures(
                        onDragEnd = {
                            scope.launch {
                                if (kotlin.math.abs(offset.value) > width * 0.35f) {
                                    haptic()
                                    offset.animateTo(if (offset.value > 0) width.toFloat() else -width.toFloat(), tween(180))
                                    currentRemove()
                                    offset.snapTo(0f)
                                } else {
                                    offset.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 500f))
                                }
                            }
                        },
                        onDragCancel = { scope.launch { offset.animateTo(0f) } },
                    ) { ch, d ->
                        ch.consume()
                        scope.launch { offset.snapTo(offset.value + d) }
                    }
                },
        ) { content() }
    }
}

/** Carte « À suivre » : le prochain son en grand, aux couleurs de sa pochette. Toucher = y passer. */
@Composable
private fun NextUpCard(title: String, artist: String, cover: String?, onClick: () -> Unit) {
    val cc = rememberUrlCoverColors(cover)
    val shape = Rounded(22)
    Row(
        Modifier.fillMaxWidth()
            .shadow(16.dp, shape, ambientColor = cc.a, spotColor = cc.a)
            .clip(shape)
            .background(androidx.compose.ui.graphics.Brush.linearGradient(listOf(androidx.compose.ui.graphics.lerp(cc.a, Color.Black, 0.3f), androidx.compose.ui.graphics.lerp(cc.b, Color.Black, 0.6f))))
            .bounceClick(pressedScale = 0.97f, onClick = onClick)
            .padding(14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Cover(model = cover, radius = 12.dp, modifier = Modifier.size(76.dp).shadow(14.dp, RoundedCornerShape(12.dp)))
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text("À suivre", color = Color.White.copy(alpha = 0.72f), fontSize = 13.sp, fontWeight = FontWeight.Bold)
            Text(title, color = Color.White, fontSize = 20.sp, lineHeight = 24.sp, fontWeight = FontWeight.Black, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (artist.isNotBlank()) Text(artist, color = Color.White.copy(alpha = 0.72f), fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
