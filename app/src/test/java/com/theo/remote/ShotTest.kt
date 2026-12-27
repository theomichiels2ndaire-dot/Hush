package com.theo.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.github.takahirom.roborazzi.captureRoboImage
import com.theo.remote.ui.InterFamily
import com.theo.remote.ui.typographyWith
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Captures d'écran rendues sans téléphone, pour vérifier le design. */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [34], qualifiers = "w411dp-h891dp-xxhdpi")
class ShotTest {
    @get:Rule val rule = createComposeRule()

    @Test fun interEllipsis() {
        rule.setContent {
            MaterialTheme(typography = typographyWith(InterFamily)) {
                Column(Modifier.width(411.dp).background(Color.Black).padding(20.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text("Lecture en cours", color = Color.Gray, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                        Text("  ·  ", color = Color.Gray, fontSize = 15.sp)
                        Text("Ce téléphone", color = Color.Green, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f, fill = false))
                    }
                    Spacer(Modifier.size(12.dp))
                    Column(Modifier.width(250.dp)) {
                        Text("FILS DE BATARD (feat. Wit.)", color = Color.Green, fontSize = 18.sp, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Laylow, Wit., Un artiste très long", color = Color.Gray, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text("Siboy, Benash, Damso", color = Color.Gray, fontSize = 15.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }
        }
        rule.onRoot().captureRoboImage("build/shots/inter_ellipsis.png")
    }

    @Test fun queue() {
        val st = Player.State(
            connected = true,
            track = Player.Track("FILS DE BATARD (feat. Wit.)", "Laylow, Wit.", "L'étrange histoire de Mr. Anderson", null, 200_000),
            isPlaying = true,
        )
        rule.setContent {
            MaterialTheme(typography = typographyWith(com.theo.remote.ui.fontFamilyOf(Features.flags.value.font))) {
                com.theo.remote.ui.QueueOverlay(st) {}
            }
        }
        rule.waitForIdle()
        rule.onRoot().captureRoboImage("build/shots/queue.png")
    }

    private val demo = Player.State(
        connected = true, hasPermission = true,
        track = Player.Track("...DE BATARD (feat. Wit.)", "Laylow, Wit.", "L'étrange histoire de Mr. Anderson", null, 200_000),
        isPlaying = true,
    )

    private fun shot(name: String, h: Int = 891, closeSetup: Boolean = false, content: @androidx.compose.runtime.Composable () -> Unit) {
        // le rendu logiciel des tests ne sait pas copier l'écran pour le flou : mode économie
        runCatching { Features.set(Features.flags.value.copy(eco = true)) }
        // les animations sans fin (diamant…) : l'horloge n'avance que quand on le demande
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme(typography = typographyWith(com.theo.remote.ui.fontFamilyOf(Features.flags.value.font))) {
                androidx.compose.foundation.layout.Box(Modifier.size(411.dp, h.dp).background(com.theo.remote.ui.Ink)) { content() }
            }
        }
        rule.mainClock.advanceTimeBy(1500)
        // l'écran du premier lancement cache l'appli : on le ferme
        if (closeSetup) { com.theo.remote.ui.SetupGate.close(androidx.test.core.app.ApplicationProvider.getApplicationContext()); rule.mainClock.advanceTimeBy(1500) }
        rule.onRoot().captureRoboImage("build/shots/$name.png")
    }

    @Test fun gym() = shot("gym") {
        GymMode.testShow(GymMode.State(active = true, startedAt = android.os.SystemClock.elapsedRealtime() - 1_380_000, sets = 4))
        com.theo.remote.ui.GymScreen(demo)
    }
    @Test fun gymRest() = shot("gym_rest") {
        val now = android.os.SystemClock.elapsedRealtime()
        GymMode.testShow(GymMode.State(active = true, startedAt = now - 1_500_000, sets = 5, restEnd = now + 52_000, restTotal = 90_000))
        com.theo.remote.ui.GymScreen(demo)
    }
    @Test fun sound() = shot("sound") {
        Eq.setPreset("rap")
        com.theo.remote.ui.SoundPanel()
    }

    @Test fun dockHome() = shot("dock_home") {
        com.theo.remote.ui.setLook("dock")
        com.theo.remote.ui.RemoteApp()
    }

    /** Une pochette de démo (aplats bien contrastés). */
    private fun demoArt() = android.graphics.Bitmap.createBitmap(600, 600, android.graphics.Bitmap.Config.ARGB_8888).also { b ->
        val c = android.graphics.Canvas(b); val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        c.drawColor(0xFFD9591C.toInt()); p.color = 0xFFFFD27A.toInt(); c.drawCircle(390f, 240f, 130f, p)
        p.color = 0xFF4A150D.toInt(); c.drawRect(40f, 230f, 190f, 600f, p); p.color = 0xFF240A08.toInt(); c.drawRect(230f, 340f, 420f, 600f, p)
    }
    private fun chordDemo() = demo.copy(track = Player.Track("Dernier étage", "Nova Sel", "Vue sur rien", demoArt(), 189_000))

    @Test fun chordHome() = shot("chord_home", closeSetup = true) {
        com.theo.remote.ui.setLook("bitchord")
        GymMode.hide()
        // un son en cours, pour voir le mini-lecteur
        Player._state.value = chordDemo()
        com.theo.remote.ui.RemoteApp()
    }
    @Test fun chordPlayer() = shot("chord_player") {
        com.theo.remote.ui.setLook("bitchord")
        val st = chordDemo()
        com.theo.remote.ui.BlurredCover(st.track?.art)
        com.theo.remote.ui.PlayerScreen(st, {}, {})
    }
    /** Le même, avec la pochette carrée et les basses allumées. */
    @Test fun chordPlayerSquare() = shot("chord_player_square") {
        com.theo.remote.ui.setLook("bitchord")
        Features.set(Features.flags.value.let { it.copy(chord = it.chord.copy(fullArt = false)) })
        val st = chordDemo()
        com.theo.remote.ui.BlurredCover(st.track?.art)
        com.theo.remote.ui.PlayerScreen(st, {}, {})
    }
    @Test fun chordLibrary() = shot("chord_library") { com.theo.remote.ui.setLook("bitchord"); com.theo.remote.ui.LibraryScreen(demo) {} }
    @Test fun chordPlaylist() = shot("chord_playlist") { com.theo.remote.ui.setLook("bitchord"); com.theo.remote.ui.PlaylistScreen(com.theo.remote.ui.FavoritesPlaylist, demo) {} }
    @Config(sdk = [34], qualifiers = "w411dp-h2200dp-xhdpi")
    @Test fun chordStyle() = shot("chord_style", 2200) { com.theo.remote.ui.setLook("bitchord"); com.theo.remote.ui.StylePanel() }

    @Test fun home() = shot("home") { com.theo.remote.ui.HomeScreen(demo, {}, {}) }
    @Test fun library() = shot("library") { com.theo.remote.ui.LibraryScreen(demo) {} }
    @Test fun search() = shot("search") { com.theo.remote.ui.SearchScreen(demo) }
    @Test fun settings() = shot("settings") { com.theo.remote.ui.SettingsScreen() }
    @Test fun player() = shot("player") { com.theo.remote.ui.PlayerScreen(demo, {}, {}) }
    @Test fun lyrics() = shot("lyrics") { com.theo.remote.ui.LyricsScreen(demo) {} }
    @Test fun stats() = shot("stats") { com.theo.remote.ui.StatsScreen() }
    @Test fun playlist() = shot("playlist") { com.theo.remote.ui.PlaylistScreen(MusicApi.Playlist("demo", "mood.", 521, null), demo) {} }

    /** Aperçu du widget « Liquide » : fond flou + gouttes de verre, dessinés comme sur le téléphone. */
    @Test fun widgetLiquide() {
        // une fausse pochette bien colorée
        val art = android.graphics.Bitmap.createBitmap(300, 300, android.graphics.Bitmap.Config.ARGB_8888)
        val ac = android.graphics.Canvas(art)
        val pp = android.graphics.Paint()
        pp.shader = android.graphics.LinearGradient(0f, 0f, 300f, 300f, intArrayOf(0xFF1B5E20.toInt(), 0xFF0D47A1.toInt(), 0xFFE65100.toInt()), null, android.graphics.Shader.TileMode.CLAMP)
        ac.drawRect(0f, 0f, 300f, 300f, pp)
        pp.shader = null; pp.color = 0xFFFFEB3B.toInt(); ac.drawCircle(200f, 90f, 60f, pp)
        val bg = com.theo.remote.LiquidWidgetArt.background(art)
        val out = android.graphics.Bitmap.createBitmap(1200, 600, android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
        c.drawBitmap(bg, null, android.graphics.RectF(0f, 0f, 1200f, 600f), p)
        c.drawBitmap(com.theo.remote.LiquidWidgetArt.rim(), null, android.graphics.RectF(0f, 0f, 1200f, 600f), p)
        c.drawBitmap(art, null, android.graphics.RectF(40f, 40f, 260f, 260f), p)
        p.color = 0xFFFFFFFF.toInt(); p.textSize = 46f; p.isFakeBoldText = true
        c.drawText("...DE BATARD", 290f, 130f, p)
        p.isFakeBoldText = false; p.color = 0xB8FFFFFF.toInt(); p.textSize = 36f
        c.drawText("Laylow, Wit.", 290f, 185f, p)
        val d = 130f
        listOf(80f to false, 380f to false, 535f to true, 760f to false).forEach { (x, milky) ->
            val size = if (milky) d * 1.18f else d
            c.drawBitmap(com.theo.remote.LiquidWidgetArt.drop(milky), null, android.graphics.RectF(x, 560f - size, x + size, 560f), p)
        }
        java.io.File("build/shots").mkdirs()
        java.io.FileOutputStream("build/shots/widget_liquide.png").use { out.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }

    /** Le diamant réaliste : une pochette sertie, l'icône et un titre. */
    @Test fun diamond() = shot("diamond") {
        Column(Modifier.padding(24.dp)) {
            androidx.compose.foundation.layout.Box(
                with(com.theo.remote.ui.DiamondTestHooks) { Modifier.size(300.dp).gemFrame(22.dp) }
                    .clip(androidx.compose.foundation.shape.RoundedCornerShape(22.dp)),
            ) {
                // une fausse pochette bien contrastée, pour voir la réfraction
                androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
                    drawRect(androidx.compose.ui.graphics.Brush.linearGradient(listOf(Color(0xFF1E3A5F), Color(0xFFB04A2F), Color(0xFFE8C468))))
                    for (i in 0 until 12) drawRect(Color.White.copy(alpha = 0.18f), topLeft = androidx.compose.ui.geometry.Offset(i * size.width / 12f, 0f), size = androidx.compose.ui.geometry.Size(size.width / 40f, size.height))
                    drawCircle(Color(0xFF111111), size.minDimension * 0.22f, androidx.compose.ui.geometry.Offset(size.width * 0.5f, size.height * 0.55f))
                    drawCircle(Color.White, size.minDimension * 0.06f, androidx.compose.ui.geometry.Offset(size.width * 0.3f, size.height * 0.3f))
                }
            }
            Spacer(Modifier.size(24.dp))
            Row(verticalAlignment = Alignment.CenterVertically) {
                com.theo.remote.ui.DiamondIcon(48.dp, lit = true)
                Spacer(Modifier.size(16.dp))
                Text("CARTIER SANTOS", color = Color.White, fontSize = 30.sp, fontWeight = FontWeight.Bold, modifier = com.theo.remote.ui.DiamondTestHooks.text())
            }
        }
    }

    /** Aperçu du widget « Studio » (4×2 et 4×1) : le vrai fond dessiné par l'appli, avec le texte et les boutons par-dessus. */
    @Test fun widgetStudio() {
        val art = android.graphics.Bitmap.createBitmap(400, 400, android.graphics.Bitmap.Config.ARGB_8888)
        val ac = android.graphics.Canvas(art)
        val pp = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG)
        pp.shader = android.graphics.LinearGradient(0f, 0f, 400f, 400f, intArrayOf(0xFF7A1E2C.toInt(), 0xFFD9573B.toInt(), 0xFF2B0F3A.toInt()), null, android.graphics.Shader.TileMode.CLAMP)
        ac.drawRect(0f, 0f, 400f, 400f, pp)
        pp.shader = null; pp.color = 0xFF111111.toInt(); ac.drawCircle(200f, 230f, 110f, pp)
        pp.color = 0xFFFFD27A.toInt(); ac.drawCircle(280f, 110f, 40f, pp)
        val d = 2.75f
        val out = android.graphics.Bitmap.createBitmap((380 * d).toInt(), (460 * d).toInt(), android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        c.drawColor(0xFF6B7F99.toInt())
        fun widget(x: Float, y: Float, wDp: Float, hDp: Float) {
            val bg = StudioWidgetArt.render(art, wDp, hDp, d)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
            val r = android.graphics.RectF(x * d, y * d, (x + wDp) * d, (y + hDp) * d)
            val save = c.save()
            c.clipPath(android.graphics.Path().apply { addRoundRect(r, StudioWidgetArt.RADIUS * d, StudioWidgetArt.RADIUS * d, android.graphics.Path.Direction.CW) })
            c.drawBitmap(bg, null, r, p)
            val pad = StudioWidgetArt.PAD
            val cs = StudioWidgetArt.cover(hDp)
            val tx = x + pad + cs + StudioWidgetArt.GAP
            val tall = StudioWidgetArt.tall(hDp)
            val medium = !tall && hDp >= 118f
            val fs = if (tall) 17f else if (medium) 16f else 15f
            // le haut du bloc titre (en dp)
            val textTop = when { tall -> y + pad + cs / 2f - 20f; medium -> y + pad; else -> y + hDp / 2f - 19f }
            p.color = 0xFFFFFFFF.toInt(); p.textSize = fs * d; p.isFakeBoldText = true
            c.drawText("...DE BATARD", tx * d, (textTop + fs) * d, p)
            p.isFakeBoldText = false; p.color = 0xADFFFFFF.toInt(); p.textSize = (fs - 3f) * d
            c.drawText("Laylow, Wit.", tx * d, (textTop + fs + 21f) * d, p)
            fun heart(cx: Float, cy: Float, sz: Float) {
                p.color = 0x8CFFFFFF.toInt(); p.textSize = sz * d
                c.drawText("♥", (cx - sz * 0.38f) * d, (cy + sz * 0.36f) * d, p)
            }
            fun controls(left: Float, cy: Float, h: Float, space: Float) {
                val side = h * 0.85f
                p.color = 0xFFFFFFFF.toInt()
                val ic = side * 0.55f
                // précédent : barre + deux triangles
                fun tri(x0: Float, w: Float, right: Boolean) {
                    val path = android.graphics.Path()
                    if (right) { path.moveTo(x0 * d, (cy - ic / 2.6f) * d); path.lineTo((x0 + w) * d, cy * d); path.lineTo(x0 * d, (cy + ic / 2.6f) * d) }
                    else { path.moveTo((x0 + w) * d, (cy - ic / 2.6f) * d); path.lineTo(x0 * d, cy * d); path.lineTo((x0 + w) * d, (cy + ic / 2.6f) * d) }
                    path.close(); c.drawPath(path, p)
                }
                val pc = left + side / 2f
                c.drawRect((pc - ic / 2f) * d, (cy - ic / 2.6f) * d, (pc - ic / 2f + ic * 0.14f) * d, (cy + ic / 2.6f) * d, p)
                tri(pc - ic / 2f + ic * 0.14f, ic * 0.43f, false); tri(pc - ic / 2f + ic * 0.57f, ic * 0.43f, false)
                val playC = left + side + space + h / 2f
                c.drawCircle(playC * d, cy * d, h / 2f * d, p)
                p.color = 0xFF111114.toInt()
                c.drawRect((playC - h * 0.13f) * d, (cy - h * 0.17f) * d, (playC - h * 0.05f) * d, (cy + h * 0.17f) * d, p)
                c.drawRect((playC + h * 0.05f) * d, (cy - h * 0.17f) * d, (playC + h * 0.13f) * d, (cy + h * 0.17f) * d, p)
                p.color = 0xFFFFFFFF.toInt()
                val nc = left + side + space * 2 + h + side / 2f
                tri(nc - ic / 2f, ic * 0.43f, true); tri(nc - ic / 2f + ic * 0.43f, ic * 0.43f, true)
                c.drawRect((nc + ic / 2f - ic * 0.14f) * d, (cy - ic / 2.6f) * d, (nc + ic / 2f) * d, (cy + ic / 2.6f) * d, p)
            }
            when {
                tall -> {
                    heart(x + wDp - pad - 20f, y + pad + cs / 2f, 22f)
                    val h = 52f; val total = h * 0.85f * 2 + 26f * 2 + h
                    controls(x + wDp / 2f - total / 2f, y + hDp - pad - h / 2f, h, 26f)
                }
                medium -> {
                    heart(x + wDp - pad - 17f, y + pad + 17f, 20f)
                    controls(tx, y + hDp - pad - 20f, 40f, 8f)
                }
                else -> {
                    val total = 40f * 0.85f * 2 + 4f + 40f
                    controls(x + wDp - pad - total, y + hDp / 2f, 40f, 2f)
                }
            }
            c.restoreToCount(save)
        }
        widget(14f, 16f, 352f, 172f)
        widget(14f, 204f, 352f, 128f)
        widget(14f, 348f, 352f, 96f)
        java.io.File("build/shots").mkdirs()
        java.io.FileOutputStream("build/shots/widget_studio.png").use { out.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
