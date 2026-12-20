package com.theo.remote

import kotlinx.coroutines.launch

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.theo.remote.ui.RemoteApp

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        // écran de démarrage avec l'onde animée (doit être appelé avant super.onCreate)
        installSplashScreen()
        super.onCreate(savedInstanceState)
        CrashLog.install(this)
        Images.install(this)
        Speed.init(this)
        MusicApi.detailDir = java.io.File(filesDir, "detail_cache")
        History.init(this)
        AutoResume.init(this)
        Recognizer.init(this) // partage TikTok : le jeton de reconnaissance doit être prêt tout de suite
        Alarm.init(this)
        Features.init(this)
        Blocked.init(this)
        LastPlay.init(this)
        com.theo.remote.ui.SmartLists.init(this)
        AudioFx.init(this)
        SkipTracker.init(this)
        PlaylistResume.init(this)
        Ratings.init(this)
        PlaylistCovers.init(this)
        LocalMusic.init(this)
        com.theo.remote.ui.Net.init(this)
        com.theo.remote.ui.SettingsFold.init(this)
        if (Features.flags.value.autoBackup) {
            val app = applicationContext
            kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO).launch { runCatching { Backup.autoBackup(app) } }
        }
        SpotifyAuth.init(this)
        handleShare(intent)
        handleShortcut(intent)
        handleCar(intent)
        // notification discrète du service (Android 13+ demande l'autorisation)
        if (android.os.Build.VERSION.SDK_INT >= 33 &&
            checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS) != android.content.pm.PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(android.Manifest.permission.POST_NOTIFICATIONS), 1)
        }
        HushService.start(this)
        if (savedInstanceState == null) wakeSpotify()
        // le reste attend que le premier écran soit dessiné : ouverture plus rapide
        // (stats, souvenirs, cartes, diagnostic… se remplissent une fraction de seconde après)
        val firstLaunch = savedInstanceState == null
        val later = Runnable {
            LastFm.init(this)
            Gestures.init(this)
            Follow.init(this)
            LyricQuotes.init(this)
            com.theo.remote.ui.TrackNotes.init(this)
            com.theo.remote.ui.HiddenGem.init(this)
            com.theo.remote.ui.LyricWords.init(this)
            StatsExclude.init(this)
            TimeCapsule.init(this)
            com.theo.remote.ui.RatePrompt.init(this)
            PlaylistPlays.init(this)
            Diag.init(this)
            Rewards.init(this)
            // récompense « Son de démarrage »
            if (firstLaunch && Features.flags.value.rewards && Rewards.isOn("sound:shh")) StartSound.play()
        }
        val mainHandler = android.os.Handler(mainLooper)
        window.decorView.post { mainHandler.post(later) }
        window.decorView.post {
            com.theo.remote.ui.Setlists.init(this)
            com.theo.remote.ui.Concerts.init(this)
            Reminder.schedule(this)
            WeeklyRecap.schedule(this)
        }
        // ton son local d'avant, en pause, là où tu l'avais laissé
        if (savedInstanceState == null && Features.flags.value.localFiles) {
            android.os.Handler(mainLooper).postDelayed({ runCatching { LocalPlayer.restore(this) } }, 1500)
        }
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        setContent {
            val f by Features.flags.collectAsState()
            val base = androidx.compose.ui.platform.LocalDensity.current
            // taille du texte choisie dans les Réglages
            androidx.compose.runtime.CompositionLocalProvider(
                androidx.compose.ui.platform.LocalDensity provides androidx.compose.ui.unit.Density(base.density, base.fontScale * f.textScale / 100f),
            ) {
                val family = com.theo.remote.ui.fontFamilyOf(f.font)
                MaterialTheme(colorScheme = darkColorScheme(), typography = com.theo.remote.ui.typographyWith(family)) {
                androidx.compose.material3.ProvideTextStyle(androidx.compose.ui.text.TextStyle(fontFamily = family)) {
                    // le noir pur change le fond partout : on redessine tout
                    androidx.compose.runtime.key(f.amoled) {
                        androidx.compose.foundation.layout.Box {
                            RemoteApp()
                            // l'ancienne fiche fixe est remplacée par les notes de version de GitHub (WhatsNewHost)
                            com.theo.remote.ui.LevelUpDialog()
                            com.theo.remote.ui.OfflineBanner()
                            // le soir : tout l'écran un peu adouci (par-dessus le reste, sans bloquer les touchers)
                            com.theo.remote.ui.NightDim()
                        }
                    }
                }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        handleShare(intent)
        handleShortcut(intent)
        handleCar(intent)
    }

    /** Ouvert depuis la notif « voiture connectée ». */
    private fun handleCar(intent: Intent?) {
        if (intent?.getBooleanExtra(AutoResume.EXTRA_CAR, false) == true) {
            com.theo.remote.ui.CarMode.open()
            intent.removeExtra(AutoResume.EXTRA_CAR)
        }
        // ouvert depuis la notif du mode muscu
        if (intent?.getBooleanExtra(GymMode.EXTRA_GYM, false) == true) {
            GymMode.open(this)
            intent.removeExtra(GymMode.EXTRA_GYM)
        }
    }

    /** « Partager → Hush » depuis Spotify, YouTube, Deezer… : on retrouve le son sur Spotify. */
    /** Raccourci de l'icône : lance la playlist choisie. */
    private fun handleShortcut(intent: Intent?) {
        if (intent?.action != PlaylistPlays.ACTION_PLAY) return
        val id = intent.getStringExtra(PlaylistPlays.EXTRA_ID) ?: return
        val name = intent.getStringExtra(PlaylistPlays.EXTRA_NAME) ?: return
        intent.action = null
        Player.start(this)
        Player.wakeInBackground(this)
        Player.setShuffle(false)
        com.theo.remote.ui.NowPlaylist.set(id)
        android.os.Handler(mainLooper).postDelayed({ Player.playPlaylist(name, id) }, 600)
    }

    private fun handleShare(intent: Intent?) {
        if (intent?.action != Intent.ACTION_SEND) return
        val text = intent.getStringExtra(Intent.EXTRA_TEXT) ?: return
        SharedLink.handle(text)
        intent.action = null
    }


    /** Spotify fermé ? On le démarre en arrière-plan, sans quitter Hush. */
    private fun wakeSpotify() {
        if (!Features.flags.value.autoOpenSpotify) return
        android.os.Handler(mainLooper).postDelayed({
            val st = Player.state.value
            if (!st.hasPermission || st.connected || isFinishing) return@postDelayed
            // en fond, sans rien afficher : le lien direct avec Spotify le réveille
            Player.wakeSpotify(this, force = true)
        }, 300)
    }

    override fun onPause() {
        super.onPause()
        HandWave.stop()
        AutoResume.foreground = false
    }

    override fun onResume() {
        super.onResume()
        HandWave.start(this)
        AutoResume.foreground = true
        // en Wi-Fi : paroles et pochettes gardées pour le hors ligne (au plus toutes les 12 h)
        PlaylistPins.load()
        OfflineCache.maybeRun(this)
        // tes diamants copiés dans une vraie playlist Spotify (option)
        DiamondSync.init(this)
        // Revient des réglages ? On re-vérifie la permission et on se rebranche.
        Player.start(this)
        // Spotify endormi : on le réveille en fond tout de suite, pour que le premier son parte sans attente
        if (!Player.state.value.connected && Features.flags.value.autoOpenSpotify) runCatching { Player.wakeSpotify(this) }
        // revient du réglage « par-dessus les autres applis » : on affiche le panneau latéral
        runCatching { com.theo.remote.ui.EdgePanel.sync(this) }
    }
}
