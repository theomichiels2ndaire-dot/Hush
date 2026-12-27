package com.theo.remote

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

/** Les options qu'on peut couper dans les Réglages (toutes actives au départ). */
object Features {

    /** Ordre par défaut des sections de l'accueil. */
    val HOME_DEFAULT = listOf("tools", "resume", "now", "foryou", "mix", "growing", "gem", "yearAgo", "skips", "chartsAgo", "shortcuts", "mood", "weekly", "moment", "releases", "upcoming", "playlists", "forgotten", "recents")

    /** Réglages du look « BitChord » (à part : Flags approche du nombre maximum d'options permis). */
    data class Chord(
        /** Réduire les animations : le fond ne bouge plus, la barre ne rebondit plus. */
        val calm: Boolean = false,
        /** Réduire le flou dynamique : des couleurs unies à la place du verre. */
        val solid: Boolean = false,
        /** Désactiver les effets de fusion : blanc pur, sans la teinte de la pochette. */
        val noBlend: Boolean = false,
        /** Meilleures performances du verre : dépoli au lieu de liquide. */
        val lightGlass: Boolean = false,
        /** Flou progressif sous la barre d'état. */
        val topBlur: Boolean = false,
        val fullArt: Boolean = true,
        /** Pochette 4:3 (plus haute que carrée). */
        val tallArt: Boolean = true,
        val pageArt: Boolean = true,
        /** La ligne de paroles au-dessus de la barre du son. */
        val lyricLine: Boolean = true,
        val lyricsBlur: Boolean = true,
        /** La pochette animée de l'album dans le lecteur, si elle existe. */
        val movingArt: Boolean = false,
    )

    data class Flags(
        val chord: Chord = Chord(),
        val translate: Boolean = true,
        val squareWidget: Boolean = true,
        val voice: Boolean = true,
        val timeTheme: Boolean = true,
        val autoBackup: Boolean = true,
        val animatedCover: Boolean = true,
        val eco: Boolean = false,
        val reminder: Boolean = true,
        val reminderHour: Int = 21,
        /** sections de l'accueil masquées */
        val hidden: Set<String> = emptySet(),
        val richNotif: Boolean = true,
        val mediaCard: Boolean = true,
        val resumeLast: Boolean = true,
        val autoOpenSpotify: Boolean = true,
        val playlistRecs: Boolean = true,
        val localFiles: Boolean = true,
        val haptics: Boolean = true,
        val flatStyle: Boolean = false,
        val antiRepeat: Boolean = true,
        /** "violet" (lilas Hush), "green", "blue", "pink", "orange" ou "cover" (couleur de la pochette) */
        val accent: String = "violet",
        val fullCover: Boolean = true,
        val compactHome: Boolean = false,
        /** objectif d'écoute en minutes par jour (0 = pas d'objectif) */
        val goalMin: Int = 60,
        val compareMonths: Boolean = true,
        val heatmap: Boolean = true,
        val smartLists: Boolean = false,
        val follow: Boolean = true,
        val quotes: Boolean = true,
        val challenges: Boolean = true,
        val eras: Boolean = true,
        val yearAgo: Boolean = true,
        val firstListen: Boolean = true,
        val records: Boolean = true,
        val idCard: Boolean = true,
        val notes: Boolean = true,
        val hiddenGem: Boolean = true,
        val discography: Boolean = true,
        val feats: Boolean = true,
        val lyricWords: Boolean = true,
        val bass: Boolean = true,
        val spatial: Boolean = true,
        val trip: Boolean = true,
        /** ordre des sections de l'accueil */
        val homeOrder: List<String> = Features.HOME_DEFAULT,
        val whatsNew: Boolean = true,
        val wrappedYear: Boolean = true,
        val weeklyRecap: Boolean = true,
        val albums: Boolean = true,
        val statsExclude: Boolean = true,
        val ambient: Boolean = true,
        val credits: Boolean = true,
        val clip: Boolean = true,
        val concerts: Boolean = true,
        val chartsAgo: Boolean = true,
        val amoled: Boolean = false,
        val leftHanded: Boolean = false,
        val statsWidget: Boolean = true,
        val seasonal: Boolean = true,
        /** "auto", "halloween", "noel", "ete" */
        val season: String = "auto",
        val setlists: Boolean = true,
        val skipDetect: Boolean = true,
        val smartShuffle: Boolean = false,
        val rewards: Boolean = true,
        /** taille du texte en % (90, 100, 110, 125) */
        val textScale: Int = 100,
        val localFade: Boolean = true,
        val localNormalize: Boolean = true,
        val resumePlaylist: Boolean = true,
        val dupWarn: Boolean = true,
        val autoLocalArt: Boolean = true,
        val folders: Boolean = true,
        val playlistSort: Boolean = true,
        val adaptiveColor: Boolean = true,
        val qsTile: Boolean = true,
        val hideSpotifyNotif: Boolean = true,
        val fixVersions: Boolean = true,
        val timeCapsule: Boolean = true,
        val ratings: Boolean = true,
        val playlistCovers: Boolean = true,
        val focusAlbum: Boolean = true,
        val edgePanel: Boolean = false,
        val playlistWidget: Boolean = true,
        val iconShortcuts: Boolean = true,
        val whereIsIt: Boolean = true,
        val deviceProfiles: Boolean = true,
        val ratingsEverywhere: Boolean = true,
        val ratePrompt: Boolean = true,
        val discover: Boolean = true,
        val videoCovers: Boolean = true,
        val silentHandoff: Boolean = true,
        val liveSearch: Boolean = true,
        val smoothChange: Boolean = true,
        val doubleTapLike: Boolean = true,
        val upcoming: Boolean = true,
        val playlistDoctor: Boolean = true,
        val growing: Boolean = true,
        val liquidGlass: Boolean = true,
        val playerGestures: Boolean = true,
        val smartHome: Boolean = true,
        val glassPanels: Boolean = true,
        val coverMorph: Boolean = true,
        val deviceChip: Boolean = true,
        val songCards: Boolean = true,
        val cardPromo: Boolean = true,
        val cardHolo: Boolean = true,
        val cardSpecial: Boolean = true,
        val cardDanger: Boolean = true,
        val cardBadges: Boolean = true,
        val statusPill: Boolean = true,
        val wavyBar: Boolean = true,
        val queueCovers: Boolean = true,
        val instantPlaylist: Boolean = true,
        val glassPlayer: Boolean = true,
        val glassTube: Boolean = true,
        val searchReset: Boolean = true,
        val simpleMode: Boolean = false,
        val crispShapes: Boolean = true,
        val threeTabs: Boolean = false,
        val undoBar: Boolean = true,
        val earlyCutAlert: Boolean = true,
        val autoUpdate: Boolean = true,
        val noDuplicates: Boolean = true,
        val instantUi: Boolean = true,
        val gestureHints: Boolean = true,
        val homeCache: Boolean = true,
        val clearStates: Boolean = true,
        val playlistCleanup: Boolean = true,
        val freshQueue: Boolean = true,
        val smartSearch: Boolean = true,
        val crashPrompt: Boolean = true,
        val dataSaver: Boolean = true,
        val safeBack: Boolean = true,
        val preloadPlaylists: Boolean = true,
        val lightUi: Boolean = true,
        val hushChain: Boolean = true,
        val ghostGuard: Boolean = true,
        val inlineLyrics: Boolean = true,
        val coverBackground: Boolean = true,
        val nightDim: Boolean = true,
        val ignoreOrbite: Boolean = true,
        val autoRetry: Boolean = true,
        val prefetchUpdate: Boolean = true,
        val batterySaver: Boolean = true,
        // ---- 3.0
        val modernIcons: Boolean = true,
        val softButtons: Boolean = true,
        val pageSheets: Boolean = true,
        val djHush: Boolean = true,
        val unifiedLibrary: Boolean = true,
        val dbEngine: Boolean = true,
        val look: String = "verre",
        val font: String = "inter",
        val appIcon: String = "classique",
        val widgetStyle: String = "noir",
        // ---- 4.0
        val lockPlayer: Boolean = true,
        val voiceControl: Boolean = true,
        val handsFree: Boolean = false,
        val orbiteBridge: Boolean = true,
        val landscape: Boolean = true,
        val instantNext: Boolean = true,
        val handWave: Boolean = true,
        val artistGuide: Boolean = true,
        val nativeResume: Boolean = true,
        /** Les sons Spotify d'une suite Hush partent d'un bloc : Spotify les enchaîne lui-même (plus d'arrêt en fin de son). */
        val nativeChain: Boolean = true,
        val favNative: Boolean = false,
        val tabLabels: Boolean = false,
        val navStyle: String = "bulle",
        val service: String = "spotify",
        val miniStyle: String = "givre",
        val undoGhost: Boolean = false,
        /** 6.0 : la refonte (design épuré, barre en verre dépoli). Coupée = l'ancien design. */
        val refonte: Boolean = true,
        /** Couleur du fond de l'appli (refonte) : un préréglage, ou « hue:<0-359> ». */
        val bgColor: String = "noir",
        /** Fond du lecteur (refonte) : « pochette » floutée, ou « couleur » du fond. */
        val playerBg: String = "pochette",
        /** « 87e écoute » sous le titre, dans le lecteur. */
        val playCount: Boolean = true,
        /** Paroles dans Orbite : la ligne en cours est envoyée à l'île. */
        val orbiteLyrics: Boolean = true,
        /** Mode voiture : le volume monte un peu avec la vitesse. */
        val speedVolume: Boolean = true,
        /** En Wi-Fi : paroles et pochettes de tes playlists gardées pour le hors ligne. */
        val offlineCache: Boolean = true,
        /** Un son passe en diamant : explosion d'éclats plein écran et vibration. */
        val diamondMoment: Boolean = true,
        /** Une vraie playlist « Diamants » sur ton compte Spotify, tenue à jour par Hush. */
        val diamondSync: Boolean = true,
        /** Lecteur : les pochettes en pile, la suivante dépasse derrière comme une carte. */
        val coverStack: Boolean = true,
        /** Paroles : la ligne chantée se remplit de gauche à droite (karaoké). */
        val karaoke: Boolean = true,
        /** Pause en douceur : le son baisse en fondu avant la pause et remonte à la reprise. */
        val softPause: Boolean = true,
        /** Mode voiture : tes sons du téléphone accélèrent un peu quand tu roules vite (sans voix aiguës). */
        val speedTempo: Boolean = true,
        /** En faisant défiler vers le bas, le mini-lecteur et la barre du bas se réduisent (ils reviennent en remontant). */
        val shrinkBars: Boolean = true,
        /** Retour prédictif : en glissant depuis le bord, la page rétrécit et laisse voir celle d'en dessous. */
        val predictiveBack: Boolean = true,
        /** Tirer l'Accueil ou la Bibliothèque vers le bas pour tout recharger. */
        val pullRefresh: Boolean = true,
        /** Appui long sur un son d'une playlist : sélection multiple (le menu du son reste dans « Plus »). */
        val multiSelect: Boolean = true,
        /** Playlists : les derniers sons ajoutés en haut par défaut (sinon l'ordre de la playlist). */
        val newestFirst: Boolean = true,
        val titlePill: Boolean = true,
        val playIconOnly: Boolean = true,
        val studio: Boolean = true,
        val djVoice: Boolean = true,
        val lyricsAlive: Boolean = true,
        val diamondReal: Boolean = true,
        val swipePlaylist: Boolean = true,
        val miniLongPress: Boolean = true,
        val scrubLyrics: Boolean = true,
        /** à droite de la barre : la durée totale au lieu du temps restant */
        val showTotalTime: Boolean = false,
        /** le DJ parle tous les N sons */
        val djVoiceEvery: Int = 1,
        /** la voix choisie (nom Android) ; vide = la plus naturelle trouvée */
        val djVoiceName: String = "",
        val fastScroll: Boolean = true,
        val stickyPlay: Boolean = true,
        val doubleTapRow: Boolean = true,
        val miniProgress: Boolean = true,
        val miniContrast: Boolean = true,
        val playlistDuration: Boolean = true,
        val addedDate: Boolean = true,
        val miniMarquee: Boolean = true,
        val lyricsAwake: Boolean = true,
        /** égaliseur 10 bandes (Son) */
        val equalizer: Boolean = true,
        /** correction des écouteurs (AutoEQ) */
        val headphoneFix: Boolean = true,
        /** mode muscu (Outils) */
        val gymMode: Boolean = true,
        val gymVoice: Boolean = true,
        val gymBuzz: Boolean = true,
        val gymSkipCalm: Boolean = true,
        val gymScreenOn: Boolean = true,
        val gymDuck: Boolean = false,
        /** durée de repos par défaut (s) */
        val gymRest: Int = 90,
        /** notif « Hush est actif » quand rien ne joue */
        val bgNotif: Boolean = false,
        /** passe les sons que Spotify ajoute hors de la playlist */
        val stayInPlaylist: Boolean = true,
    )

    private val _flags = MutableStateFlow(Flags())
    val flags: StateFlow<Flags> = _flags
    private var prefs: android.content.SharedPreferences? = null
    private var appContext: Context? = null

    fun init(context: Context) {
        if (prefs != null) return
        appContext = context.applicationContext
        val p = context.applicationContext.getSharedPreferences("hush", Context.MODE_PRIVATE)
        prefs = p
        // nouveau design (relief, flou et pochettes) : on quitte le style Pochette une fois
        if (!p.getBoolean("designV2", false)) p.edit().putBoolean("fFlat", false).putBoolean("designV2", true).apply()
        // première ouverture (pas encore de réglages enregistrés) : l'appli démarre en mode simple
        val fresh = !p.contains("fTranslate")
        _flags.value = read(p)
        applyingProfile = true
        if (fresh) set(daily(_flags.value))
        applyingProfile = false
        loadProfile()
        // 5.0 : la version fiable, une seule fois. Tes réglages d'avant sont gardés dans le profil « Perso ».
        if (!p.getBoolean("migDaily5", false)) {
            p.edit().putBoolean("migDaily5", true).apply()
            // copie de sécurité : un bouton dans les Réglages permet de tout remettre comme avant
            runCatching { copyF(p, context.applicationContext.getSharedPreferences("hush_before5", Context.MODE_PRIVATE), clear = true) }
            runCatching { setProfile(Profile.Quotidien) }
        }
        // 7.77 : le look Dock garde le verre liquide (barre, rond de recherche, mini-lecteur)
        if (!p.getBoolean("migDockLiquid", false)) {
            p.edit().putBoolean("migDockLiquid", true).apply()
            runCatching { set(_flags.value.copy(liquidGlass = true)) }
        }
        // 7.7x : look Dock (barre d'onglets + recherche à part, boutons en pilule, accent vert), une seule fois
        if (!p.getBoolean("migDock", false)) {
            p.edit().putBoolean("migDock", true).apply()
            runCatching { set(_flags.value.copy(look = "dock", flatStyle = false, liquidGlass = true, amoled = true, accent = "herbe", navStyle = "dock", miniStyle = "contour")) }
        }
        // 7.x : widget « Studio » (façon Apple Music), une seule fois
        if (!p.getBoolean("migWidgetStudio", false)) {
            p.edit().putBoolean("migWidgetStudio", true).putBoolean("migWidgetLiquide", true).apply()
            runCatching { set(_flags.value.copy(widgetStyle = "studio")) }
        }
        // 7.x : widget « Liquide » façon Orbite (pochette floutée, boutons en verre liquide), une seule fois
        if (!p.getBoolean("migWidgetLiquide", false)) {
            p.edit().putBoolean("migWidgetLiquide", true).putBoolean("migRefonte7", true).apply()
            runCatching { set(_flags.value.copy(widgetStyle = "liquide")) }
        }
        // 6.1 : widget en verre dépoli, une seule fois
        if (!p.getBoolean("migRefonte7", false)) {
            p.edit().putBoolean("migRefonte7", true).apply()
            runCatching { set(_flags.value.copy(widgetStyle = "givre")) }
        }
        // 6.0 : la refonte, une seule fois : mini-lecteur et barre en verre dépoli, 3 onglets
        if (!p.getBoolean("migRefonte6", false)) {
            p.edit().putBoolean("migRefonte6", true).apply()
            runCatching { set(_flags.value.copy(refonte = true, miniStyle = "givre", navStyle = "bulle", threeTabs = true, tabLabels = false)) }
        }
    }

    private fun before5() = appContext?.getSharedPreferences("hush_before5", Context.MODE_PRIVATE)

    /** Il reste une copie des réglages d'avant la 5.0 ? */
    fun hasBefore5(): Boolean = before5()?.all?.isNotEmpty() == true

    /** Remet exactement les réglages d'avant la 5.0 (profil Perso). */
    fun restoreBefore5() {
        val p = prefs ?: return
        val b = before5() ?: return
        if (b.all.isEmpty()) return
        applyingProfile = true
        try {
            copyF(b, p, clear = false)
            _flags.value = read(p)
            set(_flags.value)
        } finally { applyingProfile = false }
        _profile.value = Profile.Perso
        appContext?.getSharedPreferences("hush_profile", Context.MODE_PRIVATE)?.edit()?.putString("p", Profile.Perso.name)?.apply()
        b.edit().clear().apply()
    }

    private var applyingProfile = false

    private fun read(p: android.content.SharedPreferences): Flags = fixed(readRaw(p))

    /**
     * Les options qui ne sont plus réglables : leur valeur est fixée ici (fonctions rangées ou retirées,
     * ou comportements qui doivent toujours être actifs). Les Réglages ne montrent que l'utile.
     */
    private fun fixed(f: Flags) = f.copy(
        timeTheme = false,
        feats = false,
        autoBackup = true,
        reminder = false,
        richNotif = true,
        playlistRecs = false,
        localFiles = true,
        antiRepeat = true,
        smartLists = false,
        follow = false,
        quotes = false,
        challenges = false,
        eras = false,
        yearAgo = false,
        idCard = false,
        notes = false,
        hiddenGem = false,
        discography = true,
        lyricWords = false,
        trip = false,
        whatsNew = true,
        weeklyRecap = false,
        ambient = false,
        credits = false,
        clip = false,
        concerts = false,
        chartsAgo = false,
        statsWidget = true,
        seasonal = false,
        setlists = false,
        skipDetect = true,
        smartShuffle = false,
        rewards = false,
        localFade = true,
        localNormalize = true,
        resumePlaylist = true,
        dupWarn = true,
        autoLocalArt = true,
        playlistSort = true,
        fixVersions = true,
        timeCapsule = false,
        playlistCovers = true,
        focusAlbum = false,
        edgePanel = false,
        iconShortcuts = true,
        whereIsIt = false,
        ratePrompt = true,
        discover = false,
        videoCovers = false,
        silentHandoff = true,
        upcoming = false,
        playlistDoctor = false,
        growing = false,
        smartHome = false,
        coverMorph = true,
        deviceChip = false,
        songCards = false,
        cardPromo = false,
        cardHolo = false,
        cardSpecial = false,
        cardDanger = false,
        cardBadges = false,
        statusPill = true,
        instantPlaylist = false,
        searchReset = true,
        simpleMode = false,
        crispShapes = false, // vraies pilules partout (barre d'onglets, boutons)
        undoBar = true,
        earlyCutAlert = false,
        instantUi = true,
        gestureHints = true,
        homeCache = true,
        clearStates = true,
        playlistCleanup = false,
        freshQueue = true,
        smartSearch = true,
        dataSaver = true,
        safeBack = true,
        preloadPlaylists = true,
        lightUi = true,
        hushChain = false,
        ghostGuard = true,
        nightDim = true,
        ignoreOrbite = true,
        autoRetry = true,
        prefetchUpdate = true,
        batterySaver = true,
        modernIcons = true,
        softButtons = true,
        pageSheets = true,
        djHush = false,
        unifiedLibrary = false,
        dbEngine = true,
        handsFree = false,
        orbiteBridge = true,
        handWave = false,
        artistGuide = false,
        nativeResume = false,
        favNative = false,
        undoGhost = false,
    )

    private fun readRaw(p: android.content.SharedPreferences): Flags =
            Flags(
                translate = p.getBoolean("fTranslate", true),
                squareWidget = p.getBoolean("fSquare", true),
                voice = p.getBoolean("fVoice", true),
                timeTheme = p.getBoolean("fTime", true),
                autoBackup = p.getBoolean("fBackup", true),
                animatedCover = p.getBoolean("fCover", true),
                eco = p.getBoolean("fEco", false),
                reminder = p.getBoolean("fReminder", true),
                reminderHour = p.getInt("fReminderHour", 21),
                hidden = p.getStringSet("fHidden", emptySet()).orEmpty().toSet(),
                richNotif = p.getBoolean("fRichNotif", true),
                mediaCard = p.getBoolean("fMediaCard", true),
                resumeLast = p.getBoolean("fResume", true),
                autoOpenSpotify = p.getBoolean("fAutoSpotify", true),
                playlistRecs = p.getBoolean("fPlRecs", true),
                localFiles = p.getBoolean("fLocal", true),
                haptics = p.getBoolean("fHaptics", true),
                flatStyle = p.getBoolean("fFlat", false),
                antiRepeat = p.getBoolean("fAntiRepeat", true),
                // nouvelle identité : le lilas devient l'accent par défaut (une seule fois, si tu avais gardé l'ancien vert)
                accent = (p.getString("fAccent", "violet") ?: "violet").let { a ->
                    if (!p.getBoolean("rebrandOnde", false)) { val n = if (a == "green") "violet" else a; p.edit().putBoolean("rebrandOnde", true).putString("fAccent", n).apply(); n } else a
                },
                fullCover = p.getBoolean("fFullCover", true),
                compactHome = p.getBoolean("fCompact", false),
                goalMin = p.getInt("fGoal", 60),
                compareMonths = p.getBoolean("fCompare", true),
                heatmap = p.getBoolean("fHeatmap", true),
                smartLists = p.getBoolean("fSmart2", false),
                follow = p.getBoolean("fFollow", true),
                quotes = p.getBoolean("fQuotes", true),
                challenges = p.getBoolean("fChallenges", true),
                eras = p.getBoolean("fEras", true),
                yearAgo = p.getBoolean("fYearAgo", true),
                firstListen = p.getBoolean("fFirst", true),
                records = p.getBoolean("fRecords", true),
                idCard = p.getBoolean("fIdCard", true),
                notes = p.getBoolean("fNotes", true),
                hiddenGem = p.getBoolean("fGem", true),
                discography = p.getBoolean("fDisco", true),
                feats = p.getBoolean("fFeats", true),
                lyricWords = p.getBoolean("fWords", true),
                bass = p.getBoolean("fBass", true),
                spatial = p.getBoolean("fSpatial", true),
                trip = p.getBoolean("fTrip", true),
                homeOrder = p.getString("fHomeOrder", null)?.split(',')?.filter { it in HOME_DEFAULT }.orEmpty()
                    .let { saved ->
                        // une nouvelle section se place juste après celle qui la précède dans l'ordre par défaut
                        val out = saved.toMutableList()
                        HOME_DEFAULT.forEachIndexed { i, id ->
                            if (id !in out) {
                                val prev = HOME_DEFAULT.take(i).lastOrNull { it in out }
                                out.add(if (prev == null) 0 else out.indexOf(prev) + 1, id)
                            }
                        }
                        out
                    },
                whatsNew = p.getBoolean("fWhatsNew", true),
                wrappedYear = p.getBoolean("fWrappedYear", true),
                weeklyRecap = p.getBoolean("fWeekly", true),
                albums = p.getBoolean("fAlbums", true),
                statsExclude = p.getBoolean("fExclude", true),
                ambient = p.getBoolean("fAmbient", true),
                credits = p.getBoolean("fCredits", true),
                clip = p.getBoolean("fClip", true),
                concerts = p.getBoolean("fConcerts", true),
                chartsAgo = p.getBoolean("fCharts", true),
                amoled = p.getBoolean("fAmoled", false),
                leftHanded = p.getBoolean("fLeft", false),
                statsWidget = p.getBoolean("fStatsWidget", true),
                seasonal = p.getBoolean("fSeasonal", true),
                season = p.getString("fSeason", "auto") ?: "auto",
                setlists = p.getBoolean("fSetlists", true),
                skipDetect = p.getBoolean("fSkips", true),
                smartShuffle = p.getBoolean("fSmartShuffle3", false), // coupé par défaut : l'aléatoire de Spotify est instantané
                rewards = p.getBoolean("fRewards", true),
                textScale = p.getInt("fTextScale", 100),
                localFade = p.getBoolean("fLocalFade", true),
                localNormalize = p.getBoolean("fLocalNorm", true),
                resumePlaylist = p.getBoolean("fResumePl", true),
                dupWarn = p.getBoolean("fDupWarn", true),
                autoLocalArt = p.getBoolean("fLocalArt", true),
                folders = p.getBoolean("fFolders", true),
                playlistSort = p.getBoolean("fPlSort", true),
                adaptiveColor = p.getBoolean("fAdaptive", true),
                qsTile = p.getBoolean("fQsTile", true),
                hideSpotifyNotif = p.getBoolean("fHideSpotifyNotif", true),
                fixVersions = p.getBoolean("fFixVersions", true),
                timeCapsule = p.getBoolean("fCapsule", true),
                ratings = p.getBoolean("fRatings", true),
                playlistCovers = p.getBoolean("fPlCovers", true),
                focusAlbum = p.getBoolean("fFocusAlbum", true),
                edgePanel = p.getBoolean("fEdgePanel", false),
                playlistWidget = p.getBoolean("fPlWidget", true),
                iconShortcuts = p.getBoolean("fIconShortcuts", true),
                whereIsIt = p.getBoolean("fWhereIsIt", true),
                deviceProfiles = p.getBoolean("fDevProfiles", true),
                ratingsEverywhere = p.getBoolean("fRatingsAll", true),
                ratePrompt = p.getBoolean("fRatePrompt", true),
                discover = p.getBoolean("fDiscover", true),
                videoCovers = p.getBoolean("fVideoCovers", true),
                silentHandoff = p.getBoolean("fSilentHandoff", true),
                liveSearch = p.getBoolean("fLiveSearch", true),
                smoothChange = p.getBoolean("fSmoothChange", true),
                doubleTapLike = p.getBoolean("fDoubleTapLike", true),
                upcoming = p.getBoolean("fUpcoming", true),
                playlistDoctor = p.getBoolean("fPlDoctor", true),
                growing = p.getBoolean("fGrowing", true),
                liquidGlass = p.getBoolean("fLiquidGlass", true),
                playerGestures = p.getBoolean("fPlayerGestures", true),
                smartHome = p.getBoolean("fSmartHome", true),
                glassPanels = p.getBoolean("fGlassPanels", true),
                coverMorph = p.getBoolean("fCoverMorph", true),
                deviceChip = p.getBoolean("fDeviceChip", true),
                songCards = p.getBoolean("fSongCards", true),
                cardPromo = p.getBoolean("fCardPromo", true),
                cardHolo = p.getBoolean("fCardHolo", true),
                cardSpecial = p.getBoolean("fCardSpecial", true),
                cardDanger = p.getBoolean("fCardDanger", true),
                cardBadges = p.getBoolean("fCardBadges", true),
                statusPill = p.getBoolean("fStatusPill", true),
                wavyBar = p.getBoolean("fWavyBar", true),
                queueCovers = p.getBoolean("fQueueCovers", true),
                instantPlaylist = p.getBoolean("fInstantPl", true),
                glassPlayer = p.getBoolean("fGlassPlayer", true),
                glassTube = p.getBoolean("fGlassTube", true),
                searchReset = p.getBoolean("fSearchReset", true),
                simpleMode = p.getBoolean("fSimple", false),
                crispShapes = p.getBoolean("fCrisp", true),
                threeTabs = p.getBoolean("fThreeTabs", false),
                undoBar = p.getBoolean("fUndo", true),
                earlyCutAlert = p.getBoolean("fEarlyCut", true),
                autoUpdate = p.getBoolean("fAutoUpdate", true),
                noDuplicates = p.getBoolean("fNoDup", true),
                instantUi = p.getBoolean("fInstantUi", true),
                gestureHints = p.getBoolean("fHints", true),
                homeCache = p.getBoolean("fHomeCache", true),
                clearStates = p.getBoolean("fClearStates", true),
                playlistCleanup = p.getBoolean("fCleanup", true),
                freshQueue = p.getBoolean("fFreshQueue", true),
                smartSearch = p.getBoolean("fSmartSearch", true),
                crashPrompt = p.getBoolean("fCrashPrompt", true),
                dataSaver = p.getBoolean("fDataSaver", true),
                safeBack = p.getBoolean("fSafeBack", true),
                preloadPlaylists = p.getBoolean("fPreload", true),
                lightUi = p.getBoolean("fLightUi", true),
                hushChain = p.getBoolean("fHushChain3", false),
                ghostGuard = p.getBoolean("fGhostGuard", true),
                inlineLyrics = p.getBoolean("fInlineLyrics", true),
                coverBackground = p.getBoolean("fCoverBg", true),
                nightDim = p.getBoolean("fNightDim", true),
                ignoreOrbite = p.getBoolean("fIgnoreOrbite", true),
                autoRetry = p.getBoolean("fAutoRetry", true),
                prefetchUpdate = p.getBoolean("fPrefetchUpd", true),
                batterySaver = p.getBoolean("fBatterySaver", true),
                modernIcons = p.getBoolean("fIconsB", true),
                softButtons = p.getBoolean("fSoftBtn", true),
                pageSheets = p.getBoolean("fPages", true),
                djHush = p.getBoolean("fDj", true),
                unifiedLibrary = p.getBoolean("fUnified", true),
                dbEngine = p.getBoolean("fDb", true),
                look = p.getString("fLook", "verre") ?: "verre",
                font = p.getString("fFont", "inter") ?: "inter",
                appIcon = p.getString("fAppIcon", "classique") ?: "classique",
                widgetStyle = p.getString("fWidget", "noir") ?: "noir",
                lockPlayer = p.getBoolean("fLockPlayer", true),
                voiceControl = p.getBoolean("fVoice", true),
                handsFree = p.getBoolean("fHandsFree", false),
                orbiteBridge = p.getBoolean("fOrbiteBridge", true),
                landscape = p.getBoolean("fLandscape", true),
                instantNext = p.getBoolean("fInstantNext", true),
                handWave = p.getBoolean("fHandWave", true),
                artistGuide = p.getBoolean("fArtistGuide", true),
                nativeResume = p.getBoolean("fNativeResume", true),
                nativeChain = p.getBoolean("fNativeChain", true),
                favNative = p.getBoolean("fFavNative2", false),
                tabLabels = p.getBoolean("fTabLabels", false),
                navStyle = p.getString("fNavStyle", "bulle") ?: "bulle",
                service = p.getString("fService", "spotify") ?: "spotify",
                miniStyle = p.getString("fMiniStyle", "givre") ?: "givre",
                undoGhost = p.getBoolean("fUndoGhost2", false),
                refonte = p.getBoolean("fRefonte", true),
                bgColor = p.getString("fBgColor", "noir") ?: "noir",
                playerBg = p.getString("fPlayerBg", "pochette") ?: "pochette",
                playCount = p.getBoolean("fPlayCount", true),
                orbiteLyrics = p.getBoolean("fOrbiteLyrics", true),
                speedVolume = p.getBoolean("fSpeedVolume", true),
                offlineCache = p.getBoolean("fOfflineCache", true),
                diamondMoment = p.getBoolean("fDiaMoment", true),
                diamondSync = p.getBoolean("fDiaSync", true),
                coverStack = p.getBoolean("fCoverStack", true),
                karaoke = p.getBoolean("fKaraoke", true),
                softPause = p.getBoolean("fSoftPause", true),
                speedTempo = p.getBoolean("fSpeedTempo", true),
                shrinkBars = p.getBoolean("fShrinkBars", true),
                predictiveBack = p.getBoolean("fPredBack", true),
                pullRefresh = p.getBoolean("fPullRefresh", true),
                multiSelect = p.getBoolean("fMultiSelect", true),
                newestFirst = p.getBoolean("fNewestFirst", true),
                titlePill = p.getBoolean("fTitlePill", true),
                playIconOnly = p.getBoolean("fPlayIcon", true),
                studio = p.getBoolean("fStudio", true),
                djVoice = p.getBoolean("fDjVoice", true),
                lyricsAlive = p.getBoolean("fLyricsAlive", true),
                diamondReal = p.getBoolean("fDiaReal", true),
                swipePlaylist = p.getBoolean("fSwipePl", true),
                miniLongPress = p.getBoolean("fMiniLong", true),
                scrubLyrics = p.getBoolean("fScrubLyr", true),
                showTotalTime = p.getBoolean("fTotalTime", false),
                djVoiceEvery = p.getInt("fDjVoiceN", 1),
                djVoiceName = p.getString("fDjVoiceName", "") ?: "",
                fastScroll = p.getBoolean("fFastScroll", true),
                stickyPlay = p.getBoolean("fStickyPlay", true),
                doubleTapRow = p.getBoolean("fDoubleTapRow", true),
                miniProgress = p.getBoolean("fMiniProg", true),
                miniContrast = p.getBoolean("fMiniContrast", true),
                playlistDuration = p.getBoolean("fPlDuration", true),
                addedDate = p.getBoolean("fAddedDate", true),
                miniMarquee = p.getBoolean("fMiniMarquee", true),
                lyricsAwake = p.getBoolean("fLyricsAwake", true),
                equalizer = p.getBoolean("fEqualizer", true),
                headphoneFix = p.getBoolean("fHeadFix", true),
                gymMode = p.getBoolean("fGym", true),
                gymVoice = p.getBoolean("fGymVoice", true),
                gymBuzz = p.getBoolean("fGymBuzz", true),
                gymSkipCalm = p.getBoolean("fGymCalm", true),
                gymScreenOn = p.getBoolean("fGymScreen", true),
                gymDuck = p.getBoolean("fGymDuck", false),
                gymRest = p.getInt("fGymRest", 90),
                bgNotif = p.getBoolean("fBgNotif", false),
                stayInPlaylist = p.getBoolean("fStayPl", true),
                chord = Chord(
                    calm = p.getBoolean("fBcCalm", false), solid = p.getBoolean("fBcSolid", false), noBlend = p.getBoolean("fBcNoBlend", false),
                    lightGlass = p.getBoolean("fBcLight", false), topBlur = p.getBoolean("fBcTop", false),
                    fullArt = p.getBoolean("fBcFull", true), tallArt = p.getBoolean("fBcTall", true), pageArt = p.getBoolean("fBcPage", true),
                    lyricLine = p.getBoolean("fBcLine", true), lyricsBlur = p.getBoolean("fBcLyrBlur", true), movingArt = p.getBoolean("fBcMoving", false),
                ),
            )

    /** Mode simple : juste l'essentiel (accueil, recherche, biblio, lecteur), le reste se rallume dans les Réglages. */
    fun simplified(f: Flags) = f.copy(
        simpleMode = true,
        songCards = false, cardPromo = false, cardBadges = false, instantPlaylist = false, playlistDoctor = false,
        discover = false, growing = false, challenges = false, rewards = false, eras = false,
        quotes = false, records = false, idCard = false, hiddenGem = false, timeCapsule = false, ratePrompt = false,
        ratings = false, ratingsEverywhere = false, trip = false, setlists = false, seasonal = false,
        deviceProfiles = false, smartHome = false, chartsAgo = false, yearAgo = false, weeklyRecap = false,
        firstListen = false, compareMonths = false, heatmap = false, whereIsIt = false, deviceChip = false, bass = false,
        homeOrder = listOf("resume", "now", "foryou", "mix", "playlists", "recents"),
    )

    /**
     * Profil Quotidien (5.0) : la version fiable. Tout ce qui fait enchaîner les sons par Hush lui-même
     * (lent, parfois le mauvais son) est coupé ; c'est Spotify qui lit. Les extras sont rangés.
     * On garde ce que tu utilises tous les jours : playlists, recherche, basses, étoiles, paroles, mode voiture.
     * Le design (look, couleur, police, icône) n'est pas touché.
     */
    fun daily(f: Flags) = f.copy(
        simpleMode = false,
        // la lecture reste à Spotify
        hushChain = false, smartShuffle = false, favNative = false, undoGhost = false, 
        djHush = false, unifiedLibrary = false, instantPlaylist = false, nativeResume = true, instantNext = true,
        // plus de gestes ou d'alertes qui agissent tout seuls
        handWave = false, earlyCutAlert = false,
        // rangé : Stats et Cartes en boutons dans la Biblio, accueil réduit à l'utile
        threeTabs = true, smartLists = false,
        homeOrder = listOf("tools", "resume", "now", "playlists", "mix", "recents"),
        // ce que tu utilises tous les jours
        bass = true, ratings = true, ratingsEverywhere = true, inlineLyrics = true, deviceProfiles = true,
        folders = true, liveSearch = true, 
    )

    /** Allume / coupe le mode simple. En le coupant, on retrouve exactement les réglages d'avant. */
    fun setSimple(on: Boolean) {
        val was = applyingProfile
        applyingProfile = true
        try { setSimpleInner(on) } finally { applyingProfile = was }
        if (!was) {
            _profile.value = if (on) Profile.Simple else Profile.Perso
            appContext?.getSharedPreferences("hush_profile", Context.MODE_PRIVATE)?.edit()?.putString("p", _profile.value.name)?.apply()
        }
    }

    private fun setSimpleInner(on: Boolean) {
        val p = prefs ?: return
        val ctx = appContext ?: return
        val backup = ctx.getSharedPreferences("hush_full", Context.MODE_PRIVATE)
        if (on) {
            if (_flags.value.simpleMode) return
            val e = backup.edit().clear()
            for ((k, v) in p.all) if (k.startsWith("f")) when (v) {
                is Boolean -> e.putBoolean(k, v); is Int -> e.putInt(k, v); is Long -> e.putLong(k, v)
                is String -> e.putString(k, v); is Float -> e.putFloat(k, v)
                is Set<*> -> e.putStringSet(k, v.filterIsInstance<String>().toSet())
            }
            e.apply()
            set(simplified(_flags.value))
        } else {
            if (!_flags.value.simpleMode) return
            val saved = backup.all
            if (saved.isEmpty()) { set(Flags(homeOrder = HOME_DEFAULT)); return }
            val e = p.edit()
            for ((k, v) in saved) when (v) {
                is Boolean -> e.putBoolean(k, v); is Int -> e.putInt(k, v); is Long -> e.putLong(k, v)
                is String -> e.putString(k, v); is Float -> e.putFloat(k, v)
                is Set<*> -> e.putStringSet(k, v.filterIsInstance<String>().toSet())
            }
            e.commit()
            set(read(p).copy(simpleMode = false))
            backup.edit().clear().apply()
        }
    }

    // ---------- Profils (2.0) ----------
    /** Simple : l'essentiel. Complet : tout Hush, réglé par défaut. Perso : tes propres réglages. */
    enum class Profile(val label: String, val desc: String) {
        Quotidien("Quotidien", "Ce que tu utilises tous les jours, en fiable : c'est toujours Spotify qui lit et enchaîne, Hush lance et affiche. Playlists, recherche, basses, étoiles, paroles et mode voiture. Le reste est rangé, pas supprimé."),
        Simple("Simple", "Juste l'essentiel : accueil, recherche, biblio et lecteur. Idéal pour démarrer."),
        Complet("Complet", "Tout Hush, avec les réglages conseillés."),
        Perso("Perso", "Tes réglages à toi, gardés tels quels."),
    }

    private val _profile = MutableStateFlow(Profile.Perso)
    val profile: StateFlow<Profile> = _profile

    private fun copyF(from: android.content.SharedPreferences, to: android.content.SharedPreferences, clear: Boolean) {
        val e = to.edit(); if (clear) e.clear()
        for ((k, v) in from.all) if (k.startsWith("f")) when (v) {
            is Boolean -> e.putBoolean(k, v); is Int -> e.putInt(k, v); is Long -> e.putLong(k, v)
            is String -> e.putString(k, v); is Float -> e.putFloat(k, v)
            is Set<*> -> e.putStringSet(k, v.filterIsInstance<String>().toSet())
        }
        e.commit()
    }

    fun loadProfile() {
        val ctx = appContext ?: return
        val name = ctx.getSharedPreferences("hush_profile", Context.MODE_PRIVATE).getString("p", null)
        _profile.value = name?.let { n -> Profile.entries.firstOrNull { it.name == n } } ?: if (_flags.value.simpleMode) Profile.Simple else Profile.Perso
    }

    fun setProfile(to: Profile) {
        applyingProfile = true
        try { applyProfile(to) } finally { applyingProfile = false }
    }

    private fun applyProfile(to: Profile) {
        val p = prefs ?: return
        val ctx = appContext ?: return
        val perso = ctx.getSharedPreferences("hush_perso", Context.MODE_PRIVATE)
        val from = _profile.value
        if (from == to) return
        // en quittant Perso, on met tes réglages de côté pour pouvoir y revenir
        if (from == Profile.Perso) copyF(p, perso, clear = true)
        when (to) {
            Profile.Quotidien -> {
                if (_flags.value.simpleMode) setSimple(false)
                set(daily(_flags.value))
            }
            Profile.Simple -> { if (!_flags.value.simpleMode) setSimple(true) }
            Profile.Complet -> {
                if (_flags.value.simpleMode) setSimple(false)
                set(Flags(homeOrder = HOME_DEFAULT))
            }
            Profile.Perso -> {
                if (_flags.value.simpleMode) setSimple(false)
                if (perso.all.isNotEmpty()) { copyF(perso, p, clear = false); set(read(p).copy(simpleMode = false)) }
            }
        }
        _profile.value = to
        ctx.getSharedPreferences("hush_profile", Context.MODE_PRIVATE).edit().putString("p", to.name).apply()
    }

    fun set(f0: Flags) {
        val f = fixed(f0)
        val old = _flags.value
        _flags.value = f
        // tu changes une option à la main : tes réglages deviennent « Perso »
        if (!applyingProfile && old != f && _profile.value != Profile.Perso && prefs != null) {
            _profile.value = Profile.Perso
            appContext?.getSharedPreferences("hush_profile", Context.MODE_PRIVATE)?.edit()?.putString("p", Profile.Perso.name)?.apply()
        }
        prefs?.edit()
            ?.putBoolean("fTranslate", f.translate)?.putBoolean("fSquare", f.squareWidget)
            ?.putBoolean("fVoice", f.voice)?.putBoolean("fTime", f.timeTheme)?.putBoolean("fBackup", f.autoBackup)
            ?.putBoolean("fCover", f.animatedCover)?.putBoolean("fEco", f.eco)
            ?.putBoolean("fReminder", f.reminder)?.putInt("fReminderHour", f.reminderHour)
            ?.putStringSet("fHidden", f.hidden)
            ?.putBoolean("fRichNotif", f.richNotif)?.putBoolean("fMediaCard", f.mediaCard)?.putBoolean("fResume", f.resumeLast)?.putBoolean("fAutoSpotify", f.autoOpenSpotify)?.putBoolean("fPlRecs", f.playlistRecs)?.putBoolean("fLocal", f.localFiles)?.putBoolean("fHaptics", f.haptics)?.putBoolean("fFlat", f.flatStyle)?.putBoolean("fAntiRepeat", f.antiRepeat)
            ?.putString("fAccent", f.accent)?.putBoolean("fFullCover", f.fullCover)?.putBoolean("fCompact", f.compactHome)
            ?.putInt("fGoal", f.goalMin)?.putBoolean("fCompare", f.compareMonths)?.putBoolean("fHeatmap", f.heatmap)?.putBoolean("fSmart2", f.smartLists)
            ?.putBoolean("fFollow", f.follow)?.putBoolean("fQuotes", f.quotes)?.putBoolean("fChallenges", f.challenges)?.putBoolean("fEras", f.eras)
            ?.putBoolean("fYearAgo", f.yearAgo)?.putBoolean("fFirst", f.firstListen)?.putBoolean("fRecords", f.records)?.putBoolean("fIdCard", f.idCard)?.putBoolean("fNotes", f.notes)
            ?.putBoolean("fGem", f.hiddenGem)?.putBoolean("fDisco", f.discography)?.putBoolean("fFeats", f.feats)?.putBoolean("fWords", f.lyricWords)
            ?.putBoolean("fBass", f.bass)?.putBoolean("fSpatial", f.spatial)?.putBoolean("fTrip", f.trip)?.putString("fHomeOrder", f.homeOrder.joinToString(","))
            ?.putBoolean("fWhatsNew", f.whatsNew)?.putBoolean("fWrappedYear", f.wrappedYear)?.putBoolean("fWeekly", f.weeklyRecap)?.putBoolean("fAlbums", f.albums)?.putBoolean("fExclude", f.statsExclude)?.putBoolean("fAmbient", f.ambient)?.putBoolean("fCredits", f.credits)?.putBoolean("fClip", f.clip)?.putBoolean("fConcerts", f.concerts)?.putBoolean("fCharts", f.chartsAgo)?.putBoolean("fAmoled", f.amoled)?.putBoolean("fLeft", f.leftHanded)?.putBoolean("fStatsWidget", f.statsWidget)?.putBoolean("fSeasonal", f.seasonal)?.putString("fSeason", f.season)?.putBoolean("fSetlists", f.setlists)?.putBoolean("fSkips", f.skipDetect)?.putBoolean("fSmartShuffle3", f.smartShuffle)?.putBoolean("fRewards", f.rewards)?.putInt("fTextScale", f.textScale)?.putBoolean("fLocalFade", f.localFade)?.putBoolean("fLocalNorm", f.localNormalize)?.putBoolean("fResumePl", f.resumePlaylist)?.putBoolean("fDupWarn", f.dupWarn)?.putBoolean("fLocalArt", f.autoLocalArt)?.putBoolean("fFolders", f.folders)?.putBoolean("fPlSort", f.playlistSort)?.putBoolean("fAdaptive", f.adaptiveColor)?.putBoolean("fQsTile", f.qsTile)?.putBoolean("fHideSpotifyNotif", f.hideSpotifyNotif)?.putBoolean("fFixVersions", f.fixVersions)?.putBoolean("fCapsule", f.timeCapsule)?.putBoolean("fRatings", f.ratings)?.putBoolean("fPlCovers", f.playlistCovers)?.putBoolean("fFocusAlbum", f.focusAlbum)?.putBoolean("fEdgePanel", f.edgePanel)?.putBoolean("fPlWidget", f.playlistWidget)?.putBoolean("fIconShortcuts", f.iconShortcuts)?.putBoolean("fWhereIsIt", f.whereIsIt)?.putBoolean("fDevProfiles", f.deviceProfiles)?.putBoolean("fRatingsAll", f.ratingsEverywhere)?.putBoolean("fRatePrompt", f.ratePrompt)?.putBoolean("fDiscover", f.discover)?.putBoolean("fVideoCovers", f.videoCovers)?.putBoolean("fSilentHandoff", f.silentHandoff)?.putBoolean("fLiveSearch", f.liveSearch)?.putBoolean("fSmoothChange", f.smoothChange)?.putBoolean("fDoubleTapLike", f.doubleTapLike)?.putBoolean("fUpcoming", f.upcoming)?.putBoolean("fPlDoctor", f.playlistDoctor)?.putBoolean("fGrowing", f.growing)?.putBoolean("fLiquidGlass", f.liquidGlass)?.putBoolean("fPlayerGestures", f.playerGestures)?.putBoolean("fSmartHome", f.smartHome)?.putBoolean("fGlassPanels", f.glassPanels)?.putBoolean("fCoverMorph", f.coverMorph)?.putBoolean("fDeviceChip", f.deviceChip)?.putBoolean("fSongCards", f.songCards)?.putBoolean("fCardPromo", f.cardPromo)?.putBoolean("fCardHolo", f.cardHolo)?.putBoolean("fCardSpecial", f.cardSpecial)?.putBoolean("fCardDanger", f.cardDanger)?.putBoolean("fCardBadges", f.cardBadges)?.putBoolean("fStatusPill", f.statusPill)?.putBoolean("fWavyBar", f.wavyBar)?.putBoolean("fQueueCovers", f.queueCovers)?.putBoolean("fInstantPl", f.instantPlaylist)?.putBoolean("fGlassPlayer", f.glassPlayer)?.putBoolean("fGlassTube", f.glassTube)?.putBoolean("fSearchReset", f.searchReset)?.putBoolean("fSimple", f.simpleMode)?.putBoolean("fCrisp", f.crispShapes)?.putBoolean("fThreeTabs", f.threeTabs)?.putBoolean("fUndo", f.undoBar)?.putBoolean("fEarlyCut", f.earlyCutAlert)?.putBoolean("fAutoUpdate", f.autoUpdate)?.putBoolean("fNoDup", f.noDuplicates)?.putBoolean("fInstantUi", f.instantUi)?.putBoolean("fHints", f.gestureHints)?.putBoolean("fHomeCache", f.homeCache)?.putBoolean("fClearStates", f.clearStates)?.putBoolean("fCleanup", f.playlistCleanup)?.putBoolean("fFreshQueue", f.freshQueue)?.putBoolean("fSmartSearch", f.smartSearch)?.putBoolean("fCrashPrompt", f.crashPrompt)?.putBoolean("fDataSaver", f.dataSaver)?.putBoolean("fSafeBack", f.safeBack)?.putBoolean("fPreload", f.preloadPlaylists)?.putBoolean("fLightUi", f.lightUi)?.putBoolean("fHushChain3", f.hushChain)?.putBoolean("fGhostGuard", f.ghostGuard)?.putBoolean("fInlineLyrics", f.inlineLyrics)?.putBoolean("fCoverBg", f.coverBackground)?.putBoolean("fNightDim", f.nightDim)?.putBoolean("fIgnoreOrbite", f.ignoreOrbite)?.putBoolean("fAutoRetry", f.autoRetry)?.putBoolean("fPrefetchUpd", f.prefetchUpdate)?.putBoolean("fBatterySaver", f.batterySaver)?.putBoolean("fIconsB", f.modernIcons)?.putBoolean("fSoftBtn", f.softButtons)?.putBoolean("fPages", f.pageSheets)?.putBoolean("fDj", f.djHush)?.putBoolean("fUnified", f.unifiedLibrary)?.putBoolean("fDb", f.dbEngine)?.putString("fLook", f.look)?.putString("fFont", f.font)?.putString("fAppIcon", f.appIcon)?.putString("fWidget", f.widgetStyle)?.putBoolean("fLockPlayer", f.lockPlayer)?.putBoolean("fVoice", f.voiceControl)?.putBoolean("fHandsFree", f.handsFree)?.putBoolean("fOrbiteBridge", f.orbiteBridge)?.putBoolean("fLandscape", f.landscape)?.putBoolean("fInstantNext", f.instantNext)?.putBoolean("fHandWave", f.handWave)?.putBoolean("fArtistGuide", f.artistGuide)?.putBoolean("fNativeResume", f.nativeResume)?.putBoolean("fNativeChain", f.nativeChain)?.putBoolean("fFavNative2", f.favNative)?.putBoolean("fTabLabels", f.tabLabels)?.putString("fNavStyle", f.navStyle)?.putString("fService", f.service)?.putString("fMiniStyle", f.miniStyle)?.putBoolean("fUndoGhost2", f.undoGhost)?.putBoolean("fRefonte", f.refonte)?.putString("fBgColor", f.bgColor)?.putString("fPlayerBg", f.playerBg)?.putBoolean("fPlayCount", f.playCount)?.putBoolean("fOrbiteLyrics", f.orbiteLyrics)?.putBoolean("fSpeedVolume", f.speedVolume)?.putBoolean("fOfflineCache", f.offlineCache)?.putBoolean("fDiaMoment", f.diamondMoment)?.putBoolean("fDiaSync", f.diamondSync)?.putBoolean("fCoverStack", f.coverStack)?.putBoolean("fKaraoke", f.karaoke)?.putBoolean("fSoftPause", f.softPause)?.putBoolean("fSpeedTempo", f.speedTempo)?.putBoolean("fShrinkBars", f.shrinkBars)?.putBoolean("fPredBack", f.predictiveBack)?.putBoolean("fPullRefresh", f.pullRefresh)?.putBoolean("fMultiSelect", f.multiSelect)?.putBoolean("fNewestFirst", f.newestFirst)?.putBoolean("fTitlePill", f.titlePill)?.putBoolean("fPlayIcon", f.playIconOnly)?.putBoolean("fStudio", f.studio)?.putBoolean("fDjVoice", f.djVoice)?.putBoolean("fLyricsAlive", f.lyricsAlive)?.putBoolean("fDiaReal", f.diamondReal)?.putBoolean("fSwipePl", f.swipePlaylist)?.putBoolean("fMiniLong", f.miniLongPress)?.putBoolean("fScrubLyr", f.scrubLyrics)?.putBoolean("fTotalTime", f.showTotalTime)?.putInt("fDjVoiceN", f.djVoiceEvery)?.putString("fDjVoiceName", f.djVoiceName)?.putBoolean("fFastScroll", f.fastScroll)?.putBoolean("fStickyPlay", f.stickyPlay)?.putBoolean("fDoubleTapRow", f.doubleTapRow)?.putBoolean("fMiniProg", f.miniProgress)?.putBoolean("fMiniContrast", f.miniContrast)?.putBoolean("fPlDuration", f.playlistDuration)?.putBoolean("fAddedDate", f.addedDate)?.putBoolean("fMiniMarquee", f.miniMarquee)?.putBoolean("fLyricsAwake", f.lyricsAwake)?.putBoolean("fEqualizer", f.equalizer)?.putBoolean("fHeadFix", f.headphoneFix)?.putBoolean("fGym", f.gymMode)?.putBoolean("fGymVoice", f.gymVoice)?.putBoolean("fGymBuzz", f.gymBuzz)?.putBoolean("fGymCalm", f.gymSkipCalm)?.putBoolean("fGymScreen", f.gymScreenOn)?.putBoolean("fGymDuck", f.gymDuck)?.putInt("fGymRest", f.gymRest)?.putBoolean("fBgNotif", f.bgNotif)?.putBoolean("fStayPl", f.stayInPlaylist)
            ?.putBoolean("fBcCalm", f.chord.calm)?.putBoolean("fBcSolid", f.chord.solid)?.putBoolean("fBcNoBlend", f.chord.noBlend)
            ?.putBoolean("fBcLight", f.chord.lightGlass)?.putBoolean("fBcTop", f.chord.topBlur)?.putBoolean("fBcFull", f.chord.fullArt)
            ?.putBoolean("fBcTall", f.chord.tallArt)?.putBoolean("fBcPage", f.chord.pageArt)?.putBoolean("fBcLine", f.chord.lyricLine)
            ?.putBoolean("fBcLyrBlur", f.chord.lyricsBlur)?.putBoolean("fBcMoving", f.chord.movingArt)
            ?.apply()
        if (old.squareWidget != f.squareWidget) appContext?.let { setSquareWidget(it, f.squareWidget) }
        if (old.playlistWidget != f.playlistWidget) appContext?.let { ctx ->
            runCatching {
                ctx.packageManager.setComponentEnabledSetting(
                    ComponentName(ctx, PlaylistsWidgetReceiver::class.java),
                    if (f.playlistWidget) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
        if (old.iconShortcuts != f.iconShortcuts) PlaylistPlays.refreshShortcuts()
        if (old.reminder != f.reminder || old.reminderHour != f.reminderHour) appContext?.let { Reminder.schedule(it) }
        if (old.follow != f.follow || old.concerts != f.concerts || old.upcoming != f.upcoming) appContext?.let { Follow.schedule(it) }
        if (old.bass != f.bass || old.spatial != f.spatial || old.equalizer != f.equalizer || old.headphoneFix != f.headphoneFix) AudioFx.apply()
        if (old.weeklyRecap != f.weeklyRecap) appContext?.let { WeeklyRecap.schedule(it) }
        if (old.statsWidget != f.statsWidget) appContext?.let { setStatsWidget(it, f.statsWidget) }
        if (old.qsTile != f.qsTile) appContext?.let { ctx ->
            runCatching {
                ctx.packageManager.setComponentEnabledSetting(
                    ComponentName(ctx, HushTile::class.java),
                    if (f.qsTile) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                    PackageManager.DONT_KILL_APP,
                )
            }
        }
        if (!old.hideSpotifyNotif && f.hideSpotifyNotif || !old.richNotif && f.richNotif) MediaListenerService.refresh()
        if (old.localNormalize != f.localNormalize || old.localFade != f.localFade) LocalPlayer.refreshFx()
    }

    /** Le widget stats n'apparaît dans la liste des widgets que s'il est activé. */
    private fun setStatsWidget(ctx: Context, on: Boolean) {
        runCatching {
            ctx.packageManager.setComponentEnabledSetting(
                ComponentName(ctx, HushStatsReceiver::class.java),
                if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }

    /** Le widget carré n'apparaît dans la liste des widgets que s'il est activé. */
    private fun setSquareWidget(ctx: Context, on: Boolean) {
        runCatching {
            ctx.packageManager.setComponentEnabledSetting(
                ComponentName(ctx, HushSquareReceiver::class.java),
                if (on) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
                PackageManager.DONT_KILL_APP,
            )
        }
    }
}

/** Sons que tu ne veux plus qu'on te propose (Mix du jour, humeurs, blind test, accueil). */
object Blocked {
    data class Item(val key: String, val title: String, val artist: String)

    private val _items = MutableStateFlow<List<Item>>(emptyList())
    val items: StateFlow<List<Item>> = _items
    private var prefs: android.content.SharedPreferences? = null

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("hush", Context.MODE_PRIVATE)
        prefs = p
        _items.value = runCatching {
            val a = org.json.JSONArray(p.getString("blocked", "[]"))
            (0 until a.length()).map { val o = a.getJSONObject(it); Item(o.getString("k"), o.optString("t"), o.optString("a")) }
        }.getOrDefault(emptyList())
    }

    fun isBlocked(title: String, artist: String): Boolean {
        val l = _items.value
        if (l.isEmpty()) return false
        val k = Transitions.keyOf(title, artist)
        return l.any { it.key == k }
    }

    fun block(title: String, artist: String) {
        val k = Transitions.keyOf(title, artist)
        if (_items.value.any { it.key == k }) return
        _items.value = listOf(Item(k, title, artist)) + _items.value
        save()
    }

    fun unblock(key: String) {
        _items.value = _items.value.filterNot { it.key == key }
        save()
    }

    private fun save() {
        val a = org.json.JSONArray()
        _items.value.forEach { a.put(org.json.JSONObject().put("k", it.key).put("t", it.title).put("a", it.artist)) }
        prefs?.edit()?.putString("blocked", a.toString())?.apply()
    }
}

/** Couleur d'accent de l'appli (vert par défaut, ou la couleur de la pochette). */
object Accent {
    /** Couleur tirée de la pochette en cours (mise à jour par l'écran principal). */
    @Volatile var cover: Long = 0xFF5BE3A2

    val presets = listOf(
        "violet" to 0xFFB9A6FF, "green" to 0xFF5BE3A2, "blue" to 0xFF60A5FA,
        "pink" to 0xFFF472B6, "orange" to 0xFFFB923C, "cover" to 0L,
        // couleurs à débloquer avec les récompenses
        "gold" to 0xFFE8C48A, "neon" to 0xFF39FFB4, "ruby" to 0xFFFF4D6D,
        // 4.1 : encore des couleurs
        "cyan" to 0xFF22D3EE, "red" to 0xFFF87171, "lime" to 0xFFBEF264, "sand" to 0xFFE7D7C1, "white" to 0xFFF5F5F7,
        // look Dock
        "herbe" to 0xFF5CBF63,
    )

    /** Couleur libre choisie au curseur : « hue:<0-359> ». */
    fun fromHue(h: Int): Long = (android.graphics.Color.HSVToColor(floatArrayOf(h.toFloat(), 0.55f, 1f)).toLong() and 0xFFFFFFFFL)

    fun current(): Long {
        val a = Features.flags.value.accent
        // style Pochette : la couleur par défaut devient celle de la pochette en cours
        if (a == "cover" || (a == "violet" && Features.flags.value.flatStyle)) return cover
        if (a.startsWith("hue:")) return fromHue(a.removePrefix("hue:").toIntOrNull() ?: 260)
        return presets.firstOrNull { it.first == a }?.second ?: 0xFFB9A6FF
    }
}

/** Anti-répétition : sons déjà passés dans les 2 dernières heures. */
object AntiRepeat {
    fun recentKeys(): Set<String> {
        val since = System.currentTimeMillis() - 2 * 3600_000L
        return History.entries.value.filter { it.lastPlayed >= since }.map { Transitions.keyOf(it.title, it.artist) }.toSet()
    }

    /** Enlève les sons trop récents (sauf s'il n'en resterait presque plus). */
    fun <T> filter(list: List<T>, title: (T) -> String, artist: (T) -> String): List<T> {
        if (!Features.flags.value.antiRepeat) return list
        val recent = recentKeys()
        if (recent.isEmpty()) return list
        val kept = list.filterNot { Transitions.keyOf(title(it), artist(it)) in recent }
        return if (kept.size >= 5 || kept.size >= list.size / 2) kept else list
    }
}

/** Reprendre où j'en étais : on retient le dernier son et sa position. */
object LastPlay {
    data class Spot(val title: String, val artist: String, val posMs: Long, val at: Long)

    private var prefs: android.content.SharedPreferences? = null
    private var lastSaved = 0L

    fun init(context: Context) {
        if (prefs == null) prefs = context.applicationContext.getSharedPreferences("hush", Context.MODE_PRIVATE)
    }

    /** Appelé souvent pendant la lecture : on n'écrit que toutes les 10 s. */
    fun track(st: Player.State) {
        val p = prefs ?: return
        val t = st.track ?: return
        if (!st.isPlaying || t.durationMs <= 0) return
        val now = System.currentTimeMillis()
        if (now - lastSaved < 10_000) return
        lastSaved = now
        p.edit().putString("lpTitle", t.title).putString("lpArtist", t.artist)
            .putLong("lpPos", st.livePosition()).putLong("lpAt", now).apply()
    }

    fun get(): Spot? {
        val p = prefs ?: return null
        val t = p.getString("lpTitle", null) ?: return null
        val at = p.getLong("lpAt", 0)
        if (System.currentTimeMillis() - at > 3 * 24 * 3600_000L) return null
        return Spot(t, p.getString("lpArtist", "").orEmpty(), p.getLong("lpPos", 0), at)
    }

    fun dismiss() { prefs?.edit()?.remove("lpTitle")?.apply() }

    /** Relance le son et saute à l'endroit où tu t'étais arrêté. */
    suspend fun resume(context: Context, spot: Spot) {
        fun k(t: String, a: String) = Transitions.keyOf(t, a)
        val st = Player.state.value
        val same = st.track?.let { k(it.title, it.artist) == k(spot.title, spot.artist) } == true
        if (!same) {
            Player.playTitle(spot.title, spot.artist)
            var waited = 0
            while (waited < 8000) {
                kotlinx.coroutines.delay(250); waited += 250
                val t = Player.state.value.track
                if (t != null && k(t.title, t.artist) == k(spot.title, spot.artist)) break
            }
            kotlinx.coroutines.delay(400)
        } else if (!st.isPlaying) {
            Player.resume(context)
        }
        Player.seekTo((spot.posMs - 3000).coerceAtLeast(0))
        dismiss()
    }
}
