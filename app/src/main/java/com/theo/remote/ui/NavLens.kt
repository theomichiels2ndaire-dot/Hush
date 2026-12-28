package com.theo.remote.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.layout.layout
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.roundToInt

// ---------------------------------------------------------------- loupe de la barre d'onglets
//
// Comme sur iOS 26 : on pose le doigt sur la barre, une loupe de verre (plus grande que la barre) apparaît
// et suit le doigt en grossissant les icônes dessous, avec les reflets et les couleurs du prisme sur son bord.
// On lâche : l'onglet sous le doigt s'ouvre, la loupe se pose dessus puis redevient la pastille.

/** État de la loupe : sa position (centre, en px dans la barre) et son apparition (0 → 1). */
class NavLensState {
    val x = Animatable(0f)
    val shown = Animatable(0f)
    /** doigt posé en ce moment, et quand il a été levé (pour ranger la loupe si un geste se perd) */
    @Volatile var down = false
    @Volatile var upAt = 0L
}

@Composable
fun rememberNavLens(): NavLensState = remember { NavLensState() }

/**
 * Gestes de la barre : appui = la loupe apparaît sur l'onglet touché ; glisser = elle suit le doigt
 * (petit retour haptique à chaque onglet passé) ; lâcher = on ouvre l'onglet ; appui long sans bouger = [onLong].
 * [startPx] / [slotPx] : où commence le premier onglet et la largeur d'un onglet.
 */
suspend fun PointerInputScope.navLensGestures(
    lens: NavLensState,
    slots: () -> Int,
    slotPx: () -> Float,
    startPx: () -> Float,
    calm: () -> Boolean = { false },
    onTick: () -> Unit,
    onLong: (Int) -> Unit,
    onPick: (Int) -> Unit,
) = coroutineScope {
    val scope = this
    try { awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        lens.down = true
        val n = slots().coerceAtLeast(1)
        fun slotOf(x: Float) = ((x - startPx()) / slotPx()).toInt().coerceIn(0, n - 1)
        fun centerOf(i: Int) = startPx() + slotPx() * (i + 0.5f)
        var slot = slotOf(down.position.x)
        val still = calm()
        scope.launch { lens.x.snapTo(centerOf(slot)) }
        if (!still) scope.launch { lens.shown.animateTo(1f, spring(dampingRatio = 0.62f, stiffness = 520f)) }
        var longDone = false
        val longJob = scope.launch {
            delay(480)
            longDone = true
            lens.shown.animateTo(0f, tween(140))
            onLong(slot)
        }
        var moved = false
        val slop = viewConfiguration.touchSlop
        down.consume()
        while (true) {
            val ev = awaitPointerEvent()
            val ch = ev.changes.firstOrNull { it.id == down.id } ?: break
            if (!ch.pressed) { ch.consume(); break }
            if (!moved && abs(ch.position.x - down.position.x) > slop) { moved = true; longJob.cancel() }
            if (moved && !longDone) {
                val x = ch.position.x.coerceIn(startPx() + slotPx() * 0.3f, startPx() + slotPx() * (n - 0.3f))
                scope.launch { lens.x.snapTo(x) }
                val s2 = slotOf(x)
                if (s2 != slot) { slot = s2; onTick() }
            }
            ch.consume()
        }
        longJob.cancel()
        lens.down = false
        lens.upAt = android.os.SystemClock.uptimeMillis()
        if (!longDone) {
            onPick(slot)
            // la loupe se pose sur l'onglet, puis redevient la pastille
            scope.launch { lens.x.animateTo(centerOf(slot), spring(dampingRatio = 0.75f, stiffness = 420f)) }
            scope.launch {
                delay(if (moved) 120 else 200)
                lens.shown.animateTo(0f, tween(240))
            }
        }
    } } finally {
        // geste interrompu (la barre disparaît, l'écran change…) : jamais de loupe coincée à l'écran
        lens.down = false
        lens.upAt = android.os.SystemClock.uptimeMillis()
        withContext(NonCancellable) { lens.shown.snapTo(0f) }
    }
}

/**
 * La loupe elle-même, posée par-dessus la barre (même conteneur, même origine que la barre).
 * [screen] = ce qui défile sous la barre ; [bar] = les icônes de la barre (sans son verre), grossies dans la loupe.
 */
@Composable
fun NavLensView(lens: NavLensState, screen: Backdrop, bar: Backdrop, barH: Dp, calm: Boolean) {
    val a = lens.shown.value
    if (a <= 0.01f || calm) return
    // filet de sécurité : doigt levé depuis un moment et loupe encore là → on la range
    androidx.compose.runtime.LaunchedEffect(Unit) {
        while (true) {
            delay(400)
            if (!lens.down && lens.shown.value > 0f && android.os.SystemClock.uptimeMillis() - lens.upAt > 900) lens.shown.animateTo(0f, tween(200))
        }
    }
    val f by com.theo.remote.Features.flags.collectAsState()
    val liquid = f.liquidGlass && !f.eco && android.os.Build.VERSION.SDK_INT >= 33
    val density = LocalDensity.current
    // plus grande que la barre : elle déborde en haut et en bas, comme une goutte posée dessus
    val full = barH * 1.34f
    val d = full * (0.7f + 0.3f * a.coerceIn(0f, 1.2f))
    val dPx = with(density) { d.toPx() }
    val barPx = with(density) { barH.toPx() }
    Box(
        Modifier
            // la loupe est plus grande que la barre : on la mesure à sa vraie taille (sinon elle serait
            // écrasée à la hauteur de la barre et décalée vers le haut) et on la centre sur la barre
            .layout { m, _ ->
                val side = dPx.roundToInt()
                val p = m.measure(androidx.compose.ui.unit.Constraints.fixed(side, side))
                layout(0, 0) { p.place((lens.x.value - side / 2f).roundToInt(), ((barPx - side) / 2f).roundToInt()) }
            }
            .studioShadow(18.dp * a.coerceIn(0f, 1f), CircleShape),
    ) {
        if (liquid) {
            // d'abord ce qui est derrière la barre (ce qui déborde de la loupe), puis la barre grossie
            LiquidGlass(screen, CircleShape, d / 2, Modifier.fillMaxSize(), blur = 2.dp, depth = d * 0.3f, refraction = d * 0.14f, chroma = 0.5f, zoom = 1.04f, spec = 1.35f)
            Box(Modifier.fillMaxSize().clip(CircleShape).background(Color.Black.copy(alpha = 0.3f)))
            LiquidGlass(bar, CircleShape, d / 2, Modifier.fillMaxSize(), blur = 0.dp, depth = d * 0.3f, refraction = d * 0.14f, chroma = 0.5f, zoom = 1.2f, spec = 1.35f)
        } else {
            Box(Modifier.fillMaxSize().clip(CircleShape).background(Color.White.copy(alpha = 0.18f)))
        }
        // liseré de lumière : fort en haut, léger en bas
        Box(Modifier.fillMaxSize().border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.55f), Color.White.copy(alpha = 0.08f))), CircleShape))
    }
}
