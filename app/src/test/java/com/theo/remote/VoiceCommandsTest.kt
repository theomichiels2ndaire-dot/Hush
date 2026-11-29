package com.theo.remote

import com.theo.remote.VoiceCommands.Cmd
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceCommandsTest {
    private fun p(s: String) = VoiceCommands.parse(s)

    @Test fun playArtist() = assertEquals(Cmd.Play("jok'air"), p("Hush, mets du Jok'Air"))
    @Test fun playSong() = assertEquals(Cmd.Play("bonbon a la menthe"), p("joue Bonbon à la menthe"))
    @Test fun playWithFillers() = assertEquals(Cmd.Play("ninho"), p("mets moi un peu de Ninho"))
    @Test fun next() {
        assertEquals(Cmd.Next, p("Hush passe"))
        assertEquals(Cmd.Next, p("suivant"))
        assertEquals(Cmd.Next, p("ok hush, son suivant"))
    }
    @Test fun prev() = assertEquals(Cmd.Prev, p("reviens au précédent"))
    @Test fun pause() {
        assertEquals(Cmd.Pause, p("pause"))
        assertEquals(Cmd.Pause, p("mets en pause"))
    }
    @Test fun resume() = assertEquals(Cmd.Resume, p("Hush reprends"))
    @Test fun volume() {
        assertEquals(Cmd.VolUp, p("mets plus fort"))
        assertEquals(Cmd.VolDown, p("baisse le son"))
    }
    @Test fun dj() {
        assertEquals(Cmd.MoreLike, p("plus de ça"))
        assertEquals(Cmd.Never, p("jamais ça"))
        assertEquals(Cmd.Dj, p("lance DJ Hush"))
    }
    @Test fun likeVsNever() {
        assertEquals(Cmd.Like, p("j'aime ce son"))
        assertEquals(Cmd.Never, p("j'aime pas"))
    }
    @Test fun shuffle() = assertEquals(Cmd.Shuffle, p("mets en aléatoire"))
    @Test fun playlist() = assertEquals(Cmd.Playlist("200 mph"), p("lance ma playlist 200 mph"))
    @Test fun songNamedLikeCommand() = assertEquals(Cmd.Play("passe le temps de sopico"), p("mets passe le temps de Sopico"))
    @Test fun djSnakeIsASong() = assertEquals(Cmd.Play("dj snake"), p("mets DJ Snake"))
    @Test fun unknown() = assertTrue(p("quelle heure est-il") is Cmd.Unknown)
    @Test fun wake() {
        assertTrue(VoiceCommands.hasWake("Hush mets du rap"))
        assertTrue(VoiceCommands.hasWake("ok hush passe"))
        assertFalse(VoiceCommands.hasWake("on mange quoi ce soir"))
    }
}
