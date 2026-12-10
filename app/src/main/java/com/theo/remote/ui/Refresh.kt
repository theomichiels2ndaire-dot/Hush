package com.theo.remote.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.animation.core.animateFloat
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.material3.pulltorefresh.rememberPullToRefreshState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/**
 * Tirer vers le bas pour tout recharger (option). Le rond de Hush descend avec le doigt,
 * son anneau se remplit, puis tourne pendant le rechargement (au moins un court instant, pour qu'on le voie).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HushRefresh(onRefresh: suspend () -> Unit, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit) {
    val on = com.theo.remote.Features.flags.collectAsState().value.pullRefresh
    if (!on) { Box(modifier) { content() }; return }
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    val state = rememberPullToRefreshState()
    val haptic = rememberHaptic()
    PullToRefreshBox(
        isRefreshing = refreshing,
        onRefresh = {
            haptic()
            refreshing = true
            scope.launch {
                val t0 = System.currentTimeMillis()
                runCatching { onRefresh() }
                val el = System.currentTimeMillis() - t0
                if (el < 800) delay(800 - el)
                refreshing = false
            }
        },
        state = state,
        modifier = modifier,
        indicator = { HushPullIndicator(state, refreshing) },
        content = content,
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun BoxScope.HushPullIndicator(state: PullToRefreshState, refreshing: Boolean) {
    val spin = androidx.compose.animation.core.rememberInfiniteTransition(label = "pullSpin")
    val turn by spin.animateFloat(
        0f, 360f,
        androidx.compose.animation.core.infiniteRepeatable(androidx.compose.animation.core.tween(900, easing = androidx.compose.animation.core.LinearEasing)),
        label = "pullTurn",
    )
    val ring = Color.White
    Box(
        Modifier.align(Alignment.TopCenter).statusBarsPadding()
            .graphicsLayer {
                val f = if (refreshing) 1f else state.distanceFraction.coerceIn(0f, 1.4f)
                translationY = (-56).dp.toPx() + f * 72.dp.toPx()
                alpha = (f * 2f).coerceIn(0f, 1f)
                val sc = 0.6f + 0.4f * f.coerceAtMost(1f)
                scaleX = sc; scaleY = sc
            }
            .size(46.dp)
            .clip(CircleShape)
            .background(Color(0xFF16161B))
            .border(1.dp, Color.White.copy(alpha = 0.10f), CircleShape)
            .drawBehind {
                // l'anneau se remplit avec le geste, puis tourne pendant le rechargement
                val f = if (refreshing) 0.3f else state.distanceFraction.coerceIn(0f, 1f)
                val start = if (refreshing) turn - 90f else -90f
                val sw = 2.5.dp.toPx()
                drawArc(
                    ring.copy(alpha = 0.9f), start, 360f * f, useCenter = false,
                    topLeft = Offset(sw * 1.4f, sw * 1.4f), size = Size(size.width - sw * 2.8f, size.height - sw * 2.8f),
                    style = Stroke(sw, cap = StrokeCap.Round),
                )
            },
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painterResource(com.theo.remote.R.drawable.ic_launcher_fg), contentDescription = "Rafraîchir",
            modifier = Modifier.size(56.dp).graphicsLayer {
                rotationZ = if (refreshing) turn else state.distanceFraction * 180f
            },
        )
    }
}
