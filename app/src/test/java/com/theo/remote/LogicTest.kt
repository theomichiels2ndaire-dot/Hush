package com.theo.remote

import com.theo.remote.ui.SettingsCatalog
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
}
