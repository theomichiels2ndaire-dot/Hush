package com.theo.remote

import com.theo.remote.ui.SettingsCatalog
import com.theo.remote.ui.totalDuration
import com.theo.remote.ui.addedAgo
import org.junit.Assert.assertEquals
import org.junit.Test

class LogicTest {
    @Test fun versionNumbers() {
        assertEquals(23, Updater.number("v1.23"))
        assertEquals(23, Updater.number("1.23"))
        assertEquals(0, Updater.number(""))
        assertEquals(0, Updater.number("abc"))
    }

    @Test fun releaseNotes() {
        val body = "Nouveautés\n- Les sons du téléphone restent après une mise à jour\n  - Tests automatiques\n- \nautre"
        assertEquals(listOf("Les sons du téléphone restent après une mise à jour", "Tests automatiques"), WhatsNew.notesLines(body))
    }

    @Test fun settingsCatalog() {
        // chaque thème a des options, et deux options n'ont jamais le même nom
        SettingsCatalog.themes.forEach { assert(it.opts.isNotEmpty()) { "${it.title} est vide" } }
        val titles = SettingsCatalog.all.map { it.title }
        assert(titles.size == titles.toSet().size) { "doublons : " + titles.groupBy { it }.filter { it.value.size > 1 }.keys }
    }

    @Test fun durations() {
        assert(totalDuration(42 * 60_000L) == "42 min")
        assert(totalDuration(205 * 60_000L) == "3 h 25")
        assert(totalDuration(52 * 3_600_000L + 600_000L) == "52 h")
        val now = 1_000_000_000_000L
        assert(addedAgo(now - 3_600_000L, now) == "ajouté aujourd'hui")
        assert(addedAgo(now - 3 * 86_400_000L, now) == "ajouté il y a 3 j")
        assert(addedAgo(now - 21 * 86_400_000L, now) == "ajouté il y a 3 sem")
    }

    @Test fun djVoiceLine() {
        assert(DjVoice.cleanTitle("Mobali (feat. Damso)") == "Mobali")
        assert(DjVoice.cleanTitle("Comme d'hab - Remastered 2020") == "Comme d'hab")
        assert(DjVoice.line("...DE BATARD (feat. Wit.)", "Laylow, Wit.", 0) == "Ensuite, Laylow, avec ...DE BATARD.")
    }
}
