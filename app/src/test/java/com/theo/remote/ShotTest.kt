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

    private fun shot(name: String, content: @androidx.compose.runtime.Composable () -> Unit) {
        // le rendu logiciel des tests ne sait pas copier l'écran pour le flou : mode économie
        runCatching { Features.set(Features.flags.value.copy(eco = true)) }
        // les animations sans fin (diamant…) : l'horloge n'avance que quand on le demande
        rule.mainClock.autoAdvance = false
        rule.setContent {
            MaterialTheme(typography = typographyWith(com.theo.remote.ui.fontFamilyOf(Features.flags.value.font))) {
                androidx.compose.foundation.layout.Box(Modifier.size(411.dp, 891.dp).background(com.theo.remote.ui.Ink)) { content() }
            }
        }
        rule.mainClock.advanceTimeBy(1500)
        rule.onRoot().captureRoboImage("build/shots/$name.png")
    }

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
        val out = android.graphics.Bitmap.createBitmap((380 * d).toInt(), (330 * d).toInt(), android.graphics.Bitmap.Config.ARGB_8888)
        val c = android.graphics.Canvas(out)
        c.drawColor(0xFF6B7F99.toInt())
        fun widget(x: Float, y: Float, wDp: Float, hDp: Float) {
            val bg = StudioWidgetArt.render(art, wDp, hDp, d)
            val p = android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG or android.graphics.Paint.FILTER_BITMAP_FLAG)
            val r = android.graphics.RectF(x * d, y * d, (x + wDp) * d, (y + hDp) * d)
            val save = c.save()
            val path = android.graphics.Path().apply { addRoundRect(r, StudioWidgetArt.RADIUS * d, StudioWidgetArt.RADIUS * d, android.graphics.Path.Direction.CW) }
            c.clipPath(path)
            c.drawBitmap(bg, null, r, p)
            val tall = StudioWidgetArt.tall(hDp)
            val cs = StudioWidgetArt.cover(hDp)
            val tx = (x + StudioWidgetArt.PAD + cs + StudioWidgetArt.GAP) * d
            val ty = (y + StudioWidgetArt.PAD + (if (tall) cs / 2f - 12f else 2f)) * d
            p.color = 0xFFFFFFFF.toInt(); p.textSize = (if (tall) 17f else 16f) * d; p.isFakeBoldText = true
            c.drawText("...DE BATARD", tx, ty + 16f * d, p)
            p.isFakeBoldText = false; p.color = 0xADFFFFFF.toInt(); p.textSize = (if (tall) 14f else 13f) * d
            c.drawText("Laylow, Wit.", tx, ty + 35f * d, p)
            val h = if (tall) 50f else 42f
            val cy = (y + hDp - StudioWidgetArt.PAD - h / 2f) * d
            p.color = 0xFFFFFFFF.toInt()
            if (tall) {
                val seg = (wDp - 2 * StudioWidgetArt.PAD) / 5f
                c.drawCircle((x + StudioWidgetArt.PAD + seg * 2.5f) * d, cy, h / 2f * d, p)
                p.textSize = 22f * d
                c.drawText("⏮", (x + StudioWidgetArt.PAD + seg * 1.5f - 9f) * d, cy + 8f * d, p)
                c.drawText("⏭", (x + StudioWidgetArt.PAD + seg * 3.5f - 9f) * d, cy + 8f * d, p)
                c.drawText("♥", (x + StudioWidgetArt.PAD + seg * 0.5f - 8f) * d, cy + 8f * d, p)
            } else {
                val x0 = tx / d
                c.drawCircle((x0 + h + 6f + h / 2f) * d, cy, h / 2f * d, p)
                p.textSize = 20f * d
                c.drawText("⏮", (x0 + h / 2f - 9f) * d, cy + 7f * d, p)
                c.drawText("⏭", (x0 + h * 2.5f + 12f - 9f) * d, cy + 7f * d, p)
            }
            c.restoreToCount(save)
        }
        widget(14f, 20f, 352f, 172f)
        widget(14f, 210f, 352f, 104f)
        java.io.File("build/shots").mkdirs()
        java.io.FileOutputStream("build/shots/widget_studio.png").use { out.compress(android.graphics.Bitmap.CompressFormat.PNG, 100, it) }
    }
}
