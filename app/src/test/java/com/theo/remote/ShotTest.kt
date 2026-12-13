package com.theo.remote

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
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
}
