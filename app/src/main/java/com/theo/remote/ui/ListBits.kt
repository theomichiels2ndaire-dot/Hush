package com.theo.remote.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

/** Le petit cœur qui apparaît sur un son liké par double-tap. */
object LikePop {
    val last = MutableStateFlow<Pair<String, Long>?>(null)
    fun pop(id: String) { last.value = id to System.nanoTime() }
}

/** À poser par-dessus la pochette d'une ligne : un cœur qui gonfle puis s'efface. */
@Composable
fun LikePopOverlay(id: String, modifier: Modifier = Modifier) {
    val ev by LikePop.last.collectAsState()
    val mine = ev?.takeIf { it.first == id } ?: return
    val scale = remember { Animatable(0f) }
    val alpha = remember { Animatable(0f) }
    LaunchedEffect(mine.second) {
        alpha.snapTo(1f); scale.snapTo(0.3f)
        scale.animateTo(1.15f, spring(dampingRatio = 0.45f, stiffness = 500f))
        kotlinx.coroutines.delay(280)
        launch { scale.animateTo(1.4f, tween(220)) }
        alpha.animateTo(0f, tween(220))
    }
    Box(modifier.fillMaxSize().graphicsLayer { this.alpha = alpha.value }.background(Color.Black.copy(alpha = 0.35f)), contentAlignment = Alignment.Center) {
        Icon(HI.Heart, contentDescription = null, tint = Color.White, modifier = Modifier.size(26.dp).graphicsLayer { scaleX = scale.value; scaleY = scale.value })
    }
}

/**
 * Défilement rapide : une poignée à droite qu'on fait glisser pour traverser une longue liste,
 * avec une bulle qui dit où on est. Elle n'apparaît que pendant qu'on fait défiler.
 * Les lignes de la liste doivent avoir une clé qui commence par « index- » (index dans la liste affichée).
 */
@Composable
fun FastScroller(
    state: LazyListState,
    count: Int,
    label: (Int) -> String?,
    modifier: Modifier = Modifier,
    top: Dp = 0.dp,
    bottom: Dp = 0.dp,
) {
    if (count < 60) return
    val scope = rememberCoroutineScope()
    var dragging by remember { mutableStateOf(false) }
    var dragFrac by remember { mutableFloatStateOf(0f) }
    var trackH by remember { mutableIntStateOf(1) }
    // position de la 1re ligne de son dans la liste (il y a l'en-tête avant)
    var base by remember { mutableIntStateOf(1) }
    val seen by remember {
        derivedStateOf {
            state.layoutInfo.visibleItemsInfo.firstNotNullOfOrNull { info ->
                (info.key as? String)?.substringBefore('-')?.toIntOrNull()?.let { info.index - it }
            }
        }
    }
    LaunchedEffect(seen) { seen?.let { base = it } }
    val pos by remember(count) { derivedStateOf { (state.firstVisibleItemIndex - base).coerceIn(0, count - 1) } }
    val frac = if (dragging) dragFrac else pos.toFloat() / (count - 1).coerceAtLeast(1)
    val show = dragging || state.isScrollInProgress
    val alpha by animateFloatAsState(if (show) 1f else 0f, tween(if (show) 150 else 500, delayMillis = if (show) 0 else 900), label = "fsAlpha")
    val thumbW by animateFloatAsState(if (dragging) 8f else 5f, tween(150), label = "fsW")
    val density = LocalDensity.current
    val thumbH = with(density) { 46.dp.toPx() }

    fun jump() {
        val i = (dragFrac * (count - 1)).roundToInt().coerceIn(0, count - 1)
        scope.launch { state.scrollToItem(base + i) }
    }

    Box(modifier.fillMaxSize().padding(top = top, bottom = bottom)) {
        Box(
            Modifier.align(Alignment.CenterEnd).fillMaxHeight().width(28.dp)
                .onSizeChanged { trackH = it.height.coerceAtLeast(1) }
                .graphicsLayer { this.alpha = alpha }
                // invisible : on ne bloque pas les touches sur le bord des lignes
                .then(
                    if (alpha > 0.05f) Modifier.pointerInput(count) {
                        detectVerticalDragGestures(
                            onDragStart = { o -> dragging = true; dragFrac = ((o.y - thumbH / 2) / (trackH - thumbH)).coerceIn(0f, 1f); jump() },
                            onDragEnd = { dragging = false },
                            onDragCancel = { dragging = false },
                        ) { ch, dy -> ch.consume(); dragFrac = (dragFrac + dy / (trackH - thumbH)).coerceIn(0f, 1f); jump() }
                    } else Modifier,
                ),
        ) {
            Box(
                Modifier.align(Alignment.TopEnd)
                    .offset { IntOffset(-with(density) { 4.dp.roundToPx() }, (frac * (trackH - thumbH)).roundToInt()) }
                    .width(thumbW.dp).height(46.dp).clip(PillShape)
                    .background(Txt.copy(alpha = if (dragging) 0.95f else 0.6f)),
            )
        }
        // la bulle : où tu es dans la playlist
        if (dragging) {
            val i = (dragFrac * (count - 1)).roundToInt().coerceIn(0, count - 1)
            label(i)?.let { txt ->
                Box(
                    Modifier.align(Alignment.TopEnd)
                        .offset { IntOffset(-with(density) { 44.dp.roundToPx() }, (frac * (trackH - thumbH)).roundToInt()) }
                        .clip(RoundedCornerShape(14.dp)).background(Color(0xFF1C1C21).copy(alpha = 0.96f))
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                ) { Text(txt, color = Txt, fontSize = 15.sp, fontWeight = FontWeight.Bold, maxLines = 1) }
            }
        }
    }
}
