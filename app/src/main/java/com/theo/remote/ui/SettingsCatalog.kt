package com.theo.remote.ui

import android.content.Context
import com.theo.remote.Features
import kotlinx.coroutines.launch

/**
 * Hush 7 : la liste complète des options, rangée par thème. C'est la seule source :
 * la page des Réglages et la recherche en sortent toutes les deux, donc une option
 * ajoutée ici apparaît partout, et aucune ne peut plus se perdre.
 */
object SettingsCatalog {
    class O(
        val title: String,
        val sub: String,
        val get: (Features.Flags) -> Boolean,
        val set: (Features.Flags, Boolean) -> Features.Flags,
        /** Effet en plus (permission à demander…), après le changement. */
        val after: ((Context, Boolean) -> Unit)? = null,
    )
    class Theme(val title: String, val desc: String, val opts: List<O>)

    private val lockPlayerHook: (Context, Boolean) -> Unit = { ctx, on ->
        if (on && !com.theo.remote.LockPlayerActivity.allowed(ctx)) overlay(ctx)
    }
    private val edgePanelHook: (Context, Boolean) -> Unit = { ctx, on ->
        if (on && !EdgePanel.canShow(ctx)) {
            com.theo.remote.Player.showToast("Autorise Hush à s'afficher par-dessus les autres applis")
            overlay(ctx)
        }
        EdgePanel.sync(ctx)
    }
    private val autoUpdateHook: (Context, Boolean) -> Unit = { _, on ->
        if (on) kotlinx.coroutines.MainScope().launch { com.theo.remote.Updater.check(force = true) }
    }

    private fun overlay(ctx: Context) {
        runCatching {
            ctx.startActivity(
                android.content.Intent(android.provider.Settings.ACTION_MANAGE_OVERLAY_PERMISSION, android.net.Uri.parse("package:" + ctx.packageName))
                    .addFlags(android.content.Intent.FLAG_ACTIVITY_NEW_TASK)
            )
        }
    }

    /** Réglées dans « Style » en haut des Réglages : seulement dans la recherche. */
    val style: List<O> = listOf(
            O("Couleur adaptative", "Les onglets et les boutons prennent la couleur de la pochette en cours", { it.adaptiveColor }, { f, v -> f.copy(adaptiveColor = v) }),
            O("Pochette animée", "Elle respire au rythme du son dans le lecteur", { it.animatedCover }, { f, v -> f.copy(animatedCover = v) }),
            O("Accueil compact", "Cartes plus petites, plus de sons d'un coup", { it.compactHome }, { f, v -> f.copy(compactHome = v) }),
            O("Pochette floutée en fond", "Le fond du lecteur est la pochette du son, en flou (sinon : les couleurs de la pochette)", { it.coverBackground }, { f, v -> f.copy(coverBackground = v) }),
            O("Lecteur en verre", "Pochette bord à bord, grand panneau de verre, boutons en gouttes et paroles en direct", { it.glassPlayer }, { f, v -> f.copy(glassPlayer = v) }),
            O("Mode gaucher", "Cœur, menu et boutons du lecteur passent à gauche", { it.leftHanded }, { f, v -> f.copy(leftHanded = v) }),
            O("Changement de son en douceur", "La pochette glisse et le fond change de couleur en fondu à chaque nouveau son", { it.smoothChange }, { f, v -> f.copy(smoothChange = v) }),
            O("Noms sous les onglets", "Accueil, Recherche, Biblio… écrits sous chaque icône de la barre", { it.tabLabels }, { f, v -> f.copy(tabLabels = v) }),
            O("3 onglets seulement", "Accueil, Recherche et Biblio en bas ; Stats et Cartes passent en boutons en haut de la Biblio", { it.threeTabs }, { f, v -> f.copy(threeTabs = v) }),
            O("Barre ondulée", "Dans le lecteur, la partie déjà écoutée ondule pendant la lecture et s'aplatit à la pause", { it.wavyBar }, { f, v -> f.copy(wavyBar = v) }),
    )

    val themes: List<Theme> = listOf(
        Theme("Lecture", "Ce qui se passe quand tu lances, passes ou mets en pause", listOf(
            O("Rester dans la playlist", "Spotify glisse parfois des sons qui ne sont pas dans ta playlist ou ton album (aléatoire intelligent…) : Hush les passe. Reviens en arrière pour en garder un", { it.stayInPlaylist }, { f, v -> f.copy(stayInPlaylist = v) }),
            O("DJ qui parle", "Entre deux sons, une voix annonce ce qui arrive, comme à la radio. La musique baisse le temps de la phrase", { it.djVoice }, { f, v -> f.copy(djVoice = v) }),
            O("Ouvrir Spotify avec Hush", "Si Spotify est fermé, Hush le lance en arrière-plan à l'ouverture", { it.autoOpenSpotify }, { f, v -> f.copy(autoOpenSpotify = v) }),
            O("Reprendre où j'en étais", "Sur l'accueil : relancer ton dernier son au bon moment", { it.resumeLast }, { f, v -> f.copy(resumeLast = v) }),
            O("Suivant instantané", "Dès l'appui sur suivant, le prochain son s'affiche (titre, pochette) sans attendre que Spotify l'ait chargé", { it.instantNext }, { f, v -> f.copy(instantNext = v) }),
            O("Réponse immédiate", "Pause et ajout à une playlist changent tout de suite à l'écran, Spotify suit derrière", { it.instantUi }, { f, v -> f.copy(instantUi = v) }),
            O("Pause en douceur", "Le son baisse en fondu avant la pause et remonte en douceur à la reprise", { it.softPause }, { f, v -> f.copy(softPause = v) }),
            O("Spotify enchaîne lui-même", "Quand Hush lit une liste dans son ordre (derniers ajoutés, aléatoire de Hush, MASTERCLASS…), les sons Spotify partent d'un bloc : plus d'arrêt en fin de son, même écran éteint", { it.nativeChain }, { f, v -> f.copy(nativeChain = v) }),
            O("Toujours enchaîner par Hush", "Coupé : Lire passe par Spotify (suivant instantané) et Hush ne reprend la suite que si tu la réordonnes. Activé : Hush enchaîne tout dès le départ", { it.hushChain }, { f, v -> f.copy(hushChain = v) }),
            O("Retour direct dans la playlist", "Après un son d'À suivre, Hush relance une fois ta playlist Spotify au bon son, puis c'est Spotify qui enchaîne : suivant reste aussi rapide que dans Spotify", { it.nativeResume }, { f, v -> f.copy(nativeResume = v) }),
            O("Ma musique lue par Spotify", "Tes titres favoris sont lancés par Spotify lui-même (comme dans Android Auto) : suivant aussi rapide que dans Spotify. Si Spotify ne les montre pas, Hush enchaîne comme avant", { it.favNative }, { f, v -> f.copy(favNative = v) }),
            O("Aléatoire malin (plus lent)", "Jamais deux fois le même artiste d'affilée, les sons récents plus tard. Mais c'est Hush qui enchaîne : chaque suivant prend ~2,5 s. Coupé = l'aléatoire de Spotify, instantané", { it.smartShuffle }, { f, v -> f.copy(smartShuffle = v) }),
            O("Anti-répétition", "Mix, humeurs : pas un son déjà passé dans les 2 dernières heures", { it.antiRepeat }, { f, v -> f.copy(antiRepeat = v) }),
            O("Playlist sans intrus", "Quand tu lances une playlist, la file À suivre est vidée (annulable), pour que rien d'autre ne s'y glisse", { it.freshQueue }, { f, v -> f.copy(freshQueue = v) }),
            O("Reprise exacte des playlists", "Dans une playlist : Reprendre au son et à la seconde où tu l'as laissée", { it.resumePlaylist }, { f, v -> f.copy(resumePlaylist = v) }),
            O("Pour mon trajet", "Une file qui dure pile le temps de ton trajet", { it.trip }, { f, v -> f.copy(trip = v) }),
            O("DJ Hush", "Une radio sans fin dans la Bibliothèque : tes favoris, des sons oubliés et des découvertes", { it.djHush }, { f, v -> f.copy(djHush = v) }),
            O("Écoute sans distraction", "Sur la page d'un album : plein écran, pas de saut, notifs coupées, ta note à la fin", { it.focusAlbum }, { f, v -> f.copy(focusAlbum = v) }),
            O("Alerte sons coupés", "Une petite notif quand un son passe au suivant avant la fin, avec qui l'a passé", { it.earlyCutAlert }, { f, v -> f.copy(earlyCutAlert = v) }),
            O("Profils par appareil", "Ta voiture ou ton casque se connecte : volume, basses, égaliseur et mode voiture réglés pour lui (voir Appareils, en bas)", { it.deviceProfiles }, { f, v -> f.copy(deviceProfiles = v) }),
        )),
        Theme("Son", "Égaliseur, correction des écouteurs, basses, 8D et ambiances", listOf(
            O("Égaliseur", "10 bandes et des préréglages (Rap, Voix, Voiture…), dans Outils → Son", { it.equalizer }, { f, v -> f.copy(equalizer = v) }),
            O("Correction des écouteurs", "Hush corrige le son de tes écouteurs pour qu'ils sonnent juste (profils AutoEQ mesurés en labo), seulement quand ils sont branchés", { it.headphoneFix }, { f, v -> f.copy(headphoneFix = v) }),
            O("Booster de basses", "Bouton dans le lecteur : touche pour monter d'un cran, maintiens et glisse pour choisir le niveau", { it.bass }, { f, v -> f.copy(bass = v) }),
            O("Son 8D", "Le son tourne autour de ta tête (avec écouteurs)", { it.spatial }, { f, v -> f.copy(spatial = v) }),
            O("Sons d'ambiance", "Pluie, vagues, bruits doux par-dessus ta musique", { it.ambient }, { f, v -> f.copy(ambient = v) }),
        )),
        Theme("Lecteur", "L'écran du son en cours", listOf(
            O("Pochettes en pile", "Dans le lecteur, la pochette suivante dépasse derrière comme une carte, et arrive quand tu fais glisser", { it.coverStack }, { f, v -> f.copy(coverStack = v) }),
            O("Progression dans le mini-lecteur", "Une ligne fine en bas du mini-lecteur avance avec le son", { it.miniProgress }, { f, v -> f.copy(miniProgress = v) }),
            O("Appui long sur le mini-lecteur", "Ouvre le menu du son en cours : liker, ajouter à une playlist, voir l'artiste…", { it.miniLongPress }, { f, v -> f.copy(miniLongPress = v) }),
            O("Paroles en faisant glisser la barre", "Pendant que tu déplaces la barre du son, la ligne des paroles à cet endroit s'affiche au-dessus", { it.scrubLyrics }, { f, v -> f.copy(scrubLyrics = v) }),
            O("Mini-lecteur bien lisible", "Le nom de l'artiste ressort sur toutes les pochettes, même claires ou colorées", { it.miniContrast }, { f, v -> f.copy(miniContrast = v) }),
            O("Titres longs qui défilent", "Dans le mini-lecteur, un titre trop long défile doucement au lieu d'être coupé", { it.miniMarquee }, { f, v -> f.copy(miniMarquee = v) }),
            O("Double-tap pour liker", "Touche deux fois la pochette du lecteur : un gros cœur et le son passe en favori", { it.doubleTapLike }, { f, v -> f.copy(doubleTapLike = v) }),
            O("Gestes du lecteur", "Deux doigts vers le haut ou le bas : volume. Deux touches à gauche ou à droite de la pochette : -10 s / +10 s", { it.playerGestures }, { f, v -> f.copy(playerGestures = v) }),
            O("Pochette en plein écran", "Toucher la pochette dans le lecteur pour l'afficher en grand", { it.fullCover }, { f, v -> f.copy(fullCover = v) }),
            O("Pochettes vidéo", "Si l'album a une pochette animée sur Spotify, elle tourne dans le lecteur (sans son). Coupée en mode économie", { it.videoCovers }, { f, v -> f.copy(videoCovers = v) }),
            O("Appareil de lecture", "Dans le lecteur : sur quoi joue Spotify (téléphone, écouteurs, enceinte) ; touche pour changer", { it.deviceChip }, { f, v -> f.copy(deviceChip = v) }),
            O("File en pochettes", "La file d'attente en grandes pochettes : maintiens une pochette pour la déplacer", { it.queueCovers }, { f, v -> f.copy(queueCovers = v) }),
            O("Tube de verre", "Dans le lecteur en verre, la progression est un tube rempli de liquide (sinon la barre ondulée)", { it.glassTube }, { f, v -> f.copy(glassTube = v) }),
            O("Lecteur en paysage", "Tourne le téléphone : pochette et boutons à gauche, paroles ou file à droite", { it.landscape }, { f, v -> f.copy(landscape = v) }),
            O("Lecteur sur l'écran verrouillé", "Quand tu allumes l'écran pendant que ça joue : pochette, paroles et gros boutons, sans déverrouiller (demande Afficher par-dessus les autres applis)", { it.lockPlayer }, { f, v -> f.copy(lockPlayer = v) }, lockPlayerHook),
            O("Geste de la main", "Hush ouvert : passe la main au-dessus du téléphone pour le son suivant, deux fois pour revenir", { it.handWave }, { f, v -> f.copy(handWave = v) }),
        )),
        Theme("Paroles et recherche", "", listOf(
            O("Paroles dans le lecteur", "Le bouton paroles les affiche à la place de la pochette, sans ouvrir une autre page", { it.inlineLyrics }, { f, v -> f.copy(inlineLyrics = v) }),
            O("Paroles karaoké", "La ligne chantée se remplit de gauche à droite au rythme du son", { it.karaoke }, { f, v -> f.copy(karaoke = v) }),
            O("Halo sur les paroles", "Une légère lueur autour de la ligne chantée", { it.lyricsAlive }, { f, v -> f.copy(lyricsAlive = v) }),
            O("Écran allumé pendant les paroles", "Tant que les paroles sont ouvertes, l'écran ne se met pas en veille", { it.lyricsAwake }, { f, v -> f.copy(lyricsAwake = v) }),
            O("Paroles traduites", "Bouton traduire dans l'écran des paroles", { it.translate }, { f, v -> f.copy(translate = v) }),
            O("Paroles favorites", "Appui long sur une ligne des paroles pour la garder", { it.quotes }, { f, v -> f.copy(quotes = v) }),
            O("Recherche vocale", "Micro dans la recherche : mets du Jok'Air", { it.voice }, { f, v -> f.copy(voice = v) }),
            O("Résultats pendant que tu tapes", "Plus besoin de valider : la recherche se lance toute seule", { it.liveSearch }, { f, v -> f.copy(liveSearch = v) }),
            O("Recherche maline", "Tes sons déjà écoutés apparaissent dès la première lettre, et les fautes de frappe sont corrigées (drak → Drake)", { it.smartSearch }, { f, v -> f.copy(smartSearch = v) }),
            O("Recherche remise à zéro", "Quand tu changes d'onglet, la recherche s'efface : en revenant, tu retrouves ton historique", { it.searchReset }, { f, v -> f.copy(searchReset = v) }),
        )),
        Theme("Playlists", "Bibliothèque, tri, ajout et rangement", listOf(
            O("Derniers ajouts en haut", "Une playlist s'ouvre avec les sons ajoutés le plus récemment en haut (l'ordre que tu choisis sur une playlist est gardé pour elle)", { it.newestFirst }, { f, v -> f.copy(newestFirst = v) }),
            O("Durée totale des playlists", "Sous le nom d'une playlist : 784 titres · 52 h", { it.playlistDuration }, { f, v -> f.copy(playlistDuration = v) }),
            O("Boutons ronds", "En haut d'une playlist : aléatoire et lecture en ronds, à droite ; le triangle devient pause quand elle joue", { it.playIconOnly }, { f, v -> f.copy(playIconOnly = v) }),
            O("Défilement rapide", "Sur les grosses playlists, une poignée à droite pour descendre direct, avec une bulle (mois d'ajout, lettre ou numéro)", { it.fastScroll }, { f, v -> f.copy(fastScroll = v) }),
            O("Lecture toujours en haut", "Quand tu descends dans une playlist, son nom reste en haut avec un petit bouton lecture / pause", { it.stickyPlay }, { f, v -> f.copy(stickyPlay = v) }),
            O("Double-tap sur un son pour liker", "Deux touches sur un son d'une playlist ou de la recherche l'ajoutent à tes Titres likés (un seul tap attend alors un court instant)", { it.doubleTapRow }, { f, v -> f.copy(doubleTapRow = v) }),
            O("Glisser vers la droite : playlist", "Glisser un son vers la droite ouvre le choix de la playlist où l'ajouter (vers la gauche : la file)", { it.swipePlaylist }, { f, v -> f.copy(swipePlaylist = v) }),
            O("Date d'ajout des sons", "Triée par date d'ajout, chaque son affiche quand tu l'as ajouté (il y a 3 j…)", { it.addedDate }, { f, v -> f.copy(addedDate = v) }),
            O("Sélection multiple", "Appui long sur un son d'une playlist : tu coches plusieurs sons, puis À suivre, Ajouter à… ou Retirer d'un coup (le menu du son est dans « Plus »)", { it.multiSelect }, { f, v -> f.copy(multiSelect = v) }),
            O("Chercher et trier dans une playlist", "Recherche + tri par titre, artiste, album ou durée", { it.playlistSort }, { f, v -> f.copy(playlistSort = v) }),
            O("Dossiers de playlists", "Dans la Biblio : maintiens une playlist pour la ranger (Voiture…)", { it.folders }, { f, v -> f.copy(folders = v) }),
            O("Pochettes de playlists perso", "Une photo de ta galerie ou la mosaïque des sons (appui long sur la pochette d'une playlist)", { it.playlistCovers }, { f, v -> f.copy(playlistCovers = v) }),
            O("Recommandations dans les playlists", "En bas de tes playlists : des sons proches, à ajouter en un tap", { it.playlistRecs }, { f, v -> f.copy(playlistRecs = v) }),
            O("Pas de doublons dans les playlists", "Un son déjà dans une playlist n'y est pas ajouté une 2e fois", { it.noDuplicates }, { f, v -> f.copy(noDuplicates = v) }),
            O("Anti-doublons", "Ajouter un son déjà présent dans une playlist ne le rajoute pas", { it.dupWarn }, { f, v -> f.copy(dupWarn = v) }),
            O("Où est ce son ?", "Dans le menu d'un son : les playlists où il est déjà rangé", { it.whereIsIt }, { f, v -> f.copy(whereIsIt = v) }),
            O("Docteur de playlist", "Bouton en haut de tes playlists : doublons, sons indisponibles et sons toujours passés, à retirer en un toucher", { it.playlistDoctor }, { f, v -> f.copy(playlistDoctor = v) }),
            O("Nettoyage mensuel", "Une fois par mois, Hush te propose de retirer les sons que tu passes toujours dans une playlist", { it.playlistCleanup }, { f, v -> f.copy(playlistCleanup = v) }),
            O("Playlists intelligentes", "Dans la Biblio : des playlists qui se remplissent toutes seules", { it.smartLists }, { f, v -> f.copy(smartLists = v) }),
            O("Playlist instantanée", "Dans la Biblio : écris rap FR calme pour la nuit et Hush fait la playlist avec tes favoris", { it.instantPlaylist }, { f, v -> f.copy(instantPlaylist = v) }),
            O("Bibliothèque unifiée", "Tes sons Spotify et tes fichiers du téléphone ensemble : une seule recherche, un seul onglet Sons", { it.unifiedLibrary }, { f, v -> f.copy(unifiedLibrary = v) }),
            O("Playlists gardées sur le téléphone", "En Wi-Fi et en charge, Hush garde tes playlists en entier : tout s'ouvre et se mélange direct, même hors connexion", { it.preloadPlaylists }, { f, v -> f.copy(preloadPlaylists = v) }),
            O("Hors ligne", "En Wi-Fi, Hush garde les paroles et pochettes de tes playlists de voiture, épinglées et de tes likes", { it.offlineCache }, { f, v -> f.copy(offlineCache = v) }),
            O("Bouton Annuler", "5 s pour revenir en arrière après avoir retiré un son, vidé la file ou changé l'ordre", { it.undoBar }, { f, v -> f.copy(undoBar = v) }),
        )),
        Theme("MASTERCLASS et notes", "Tes étoiles, tes diamants et tes mémos", listOf(
            O("Pochette en cristal", "Sons MASTERCLASS : la pochette semble taillée dans un cristal, avec un biseau transparent qui réfracte l'image et des éclats qui suivent l'inclinaison du téléphone. Coupé : le cristal rose et violet", { it.diamondReal }, { f, v -> f.copy(diamondReal = v) }),
            O("Mes notes", "Note tes albums et tes sons sur 5 avec une phrase d'avis, façon Letterboxd", { it.ratings }, { f, v -> f.copy(ratings = v) }),
            O("Tes notes partout", "Tes étoiles à côté des sons dans les playlists, albums, recherche et file", { it.ratingsEverywhere }, { f, v -> f.copy(ratingsEverywhere = v) }),
            O("Sons à noter", "À la fin d'un son écouté souvent mais pas noté, une petite bulle te propose de le noter", { it.ratePrompt }, { f, v -> f.copy(ratePrompt = v) }),
            O("Moment MASTERCLASS", "Quand tu mets un son en MASTERCLASS (le diamant) : explosion d'éclats sur tout l'écran et vibration", { it.diamondMoment }, { f, v -> f.copy(diamondMoment = v) }),
            O("MASTERCLASS sur Spotify", "Une playlist MASTERCLASS sur ton compte Spotify, tenue à jour par Hush (tu la retrouves dans l'appli Spotify, en voiture, sur PC)", { it.diamondSync }, { f, v -> f.copy(diamondSync = v) }),
            O("Notes sur un son", "Un mémo perso par son (⋯ dans le lecteur)", { it.notes }, { f, v -> f.copy(notes = v) }),
            O("Message au futur toi", "Une note sur un son qui ressort quand tu le réécoutes, des mois plus tard", { it.timeCapsule }, { f, v -> f.copy(timeCapsule = v) }),
        )),
        Theme("Cartes de sons", "Bronze, Argent, Or, Diamant", listOf(
            O("Cartes de sons", "Onglet Cartes à la place de Stats : tes sons classés Bronze, Argent, Or, Diamant selon tes écoutes. Les stats passent en bouton dans la Bibliothèque", { it.songCards }, { f, v -> f.copy(songCards = v) }),
            O("Annonce quand une carte monte", "Un écran Nouvelle carte quand un son passe au rang du dessus (seulement quand Hush est ouvert)", { it.cardPromo }, { f, v -> f.copy(cardPromo = v) }),
            O("Cartes qui brillent", "Le reflet des cartes Diamant et Or suit l'inclinaison du téléphone ; en grand, la carte penche sous ton doigt", { it.cardHolo }, { f, v -> f.copy(cardHolo = v) }),
            O("Cartes rares", "Édition spéciale avec cadre animé pour ton son n°1 du mois et les sons écoutés 100 fois", { it.cardSpecial }, { f, v -> f.copy(cardSpecial = v) }),
            O("Cartes en danger", "Un badge sur les cartes qui vont bientôt redescendre, avec un bouton pour les relancer", { it.cardDanger }, { f, v -> f.copy(cardDanger = v) }),
            O("Rang des sons partout", "Un petit losange de la couleur du rang à côté du titre dans le lecteur et dans les listes", { it.cardBadges }, { f, v -> f.copy(cardBadges = v) }),
        )),
        Theme("Stats", "", listOf(
            O("Comparer les mois", "Ce mois-ci contre le mois dernier", { it.compareMonths }, { f, v -> f.copy(compareMonths = v) }),
            O("Carte des heures", "Quand tu écoutes le plus, par jour et par heure", { it.heatmap }, { f, v -> f.copy(heatmap = v) }),
            O("Défis de la semaine", "3 petits défis chaque lundi, avec ta progression", { it.challenges }, { f, v -> f.copy(challenges = v) }),
            O("Sons d'une époque", "Tes sons de chaque saison passée, à réécouter", { it.eras }, { f, v -> f.copy(eras = v) }),
            O("Première écoute", "La date où tu as découvert un son ou un artiste", { it.firstListen }, { f, v -> f.copy(firstListen = v) }),
            O("Tes records", "Ta plus longue session, ta plus grosse journée…", { it.records }, { f, v -> f.copy(records = v) }),
            O("Carte d'identité musicale", "Ton profil d'auditeur, à partager en story", { it.idCard }, { f, v -> f.copy(idCard = v) }),
            O("Featurings", "La carte des collabs entre tes artistes", { it.feats }, { f, v -> f.copy(feats = v) }),
            O("Tes mots", "Les mots qui reviennent le plus dans tes paroles", { it.lyricWords }, { f, v -> f.copy(lyricWords = v) }),
            O("Wrapped de l'année", "Ton année en musique, façon story", { it.wrappedYear }, { f, v -> f.copy(wrappedYear = v) }),
            O("Tes albums", "Classement de tes albums et ceux écoutés en entier", { it.albums }, { f, v -> f.copy(albums = v) }),
            O("Exclure des sons des stats", "Appui long sur un son → Ne pas compter dans mes stats", { it.statsExclude }, { f, v -> f.copy(statsExclude = v) }),
            O("Sons souvent passés", "Repère les sons que tu zappes et propose de les masquer", { it.skipDetect }, { f, v -> f.copy(skipDetect = v) }),
        )),
        Theme("Accueil", "", listOf(
            O("Accueil selon le moment", "L'ordre des sections de l'accueil change : nouveautés et sons calmes le matin, mix et 5 étoiles le soir", { it.smartHome }, { f, v -> f.copy(smartHome = v) }),
            O("Il y a un an", "Sur l'accueil : ce que tu écoutais il y a un an", { it.yearAgo }, { f, v -> f.copy(yearAgo = v) }),
            O("Son caché du jour", "Sur l'accueil : un son d'un de tes artistes jamais écouté", { it.hiddenGem }, { f, v -> f.copy(hiddenGem = v) }),
            O("N°1 en France il y a 5 ans", "Sur l'accueil : le tube de la même semaine, 5 ans plus tôt", { it.chartsAgo }, { f, v -> f.copy(chartsAgo = v) }),
            O("Sorties à venir", "Sur l'accueil : les albums annoncés de tes artistes avec un compte à rebours, et une notif le jour J", { it.upcoming }, { f, v -> f.copy(upcoming = v) }),
            O("Playlist qui grandit", "Chaque lundi sur l'accueil : des sons proches de tes 5 étoiles, à garder ou jeter", { it.growing }, { f, v -> f.copy(growing = v) }),
            O("Écrans allégés", "Accueil et lecteur sans les sections et petits textes secondaires (date, album, cartes…)", { it.lightUi }, { f, v -> f.copy(lightUi = v) }),
        )),
        Theme("Animations et confort", "", listOf(
            O("Look Studio", "Sobre, inspiré d'Apple Music : police Inter, noir pur, coins plus nets, gras plus léger, ombres sans lueur colorée", { it.studio }, { f, v -> f.copy(studio = v) }),
            O("Thème selon l'heure", "Couleurs plus chaudes le soir, plus sombres la nuit", { it.timeTheme }, { f, v -> f.copy(timeTheme = v) }),
            O("Thèmes de saison", "Halloween, Noël, été : couleurs et petites animations sur l'accueil", { it.seasonal }, { f, v -> f.copy(seasonal = v) }),
            O("Mode nuit automatique", "De 21 h à 7 h, l'écran de Hush est un peu adouci pour ne pas t'éblouir", { it.nightDim }, { f, v -> f.copy(nightDim = v) }),
            O("Mode économie", "Coupe le flou, les fonds animés et la pochette animée", { it.eco }, { f, v -> f.copy(eco = v) }),
            O("Titre en pilule", "En faisant défiler, le nom de la page (Accueil, Bibliothèque…) flotte dans une petite pilule en haut au lieu d'une barre", { it.titlePill }, { f, v -> f.copy(titlePill = v) }),
            O("Barre qui se rétracte", "En faisant défiler vers le bas, le mini-lecteur et la barre du bas se réduisent ; ils reviennent quand tu remontes", { it.shrinkBars }, { f, v -> f.copy(shrinkBars = v) }),
            O("Retour prédictif", "En glissant depuis le bord, la page rétrécit et laisse voir celle d'en dessous ; reviens en arrière pour annuler", { it.predictiveBack }, { f, v -> f.copy(predictiveBack = v) }),
            O("Tirer pour rafraîchir", "Tire l'Accueil ou la Bibliothèque vers le bas pour tout recharger", { it.pullRefresh }, { f, v -> f.copy(pullRefresh = v) }),
            O("Pochette qui s'envole", "En ouvrant une playlist, sa pochette grandit depuis la grille jusqu'en haut de la page", { it.coverMorph }, { f, v -> f.copy(coverMorph = v) }),
            O("Panneaux en verre", "Outils, Réglages et autres pages : une grande plaque de verre flottante au lieu d'un plein écran", { it.glassPanels }, { f, v -> f.copy(glassPanels = v) }),
            O("Pages au lieu de fenêtres", "Réglages, Stats, DJ Hush, Mes notes… s'ouvrent comme une vraie page avec une flèche retour", { it.pageSheets }, { f, v -> f.copy(pageSheets = v) }),
            O("Formes nettes", "Coins moins arrondis sur les cartes et les boutons, les boutons ronds restent ronds (relance l'appli pour tout voir)", { it.crispShapes }, { f, v -> f.copy(crispShapes = v) }),
            O("Boutons rectangles adoucis", "Les boutons ne sont plus des pilules mais des rectangles aux bords doux", { it.softButtons }, { f, v -> f.copy(softButtons = v) }),
            O("Nouvelles icônes", "Icônes pleines aux coins arrondis de Hush 3.0 (coupé : les icônes d'avant)", { it.modernIcons }, { f, v -> f.copy(modernIcons = v) }),
            O("Affichage instantané", "Les écrans apparaissent d'un coup (sans cascade) et tes playlists s'affichent depuis le téléphone avant la mise à jour", { it.homeCache }, { f, v -> f.copy(homeCache = v) }),
            O("Retour haptique", "Une petite vibration sur chaque bouton", { it.haptics }, { f, v -> f.copy(haptics = v) }),
            O("Bulles d'aide", "Explique une fois les gestes cachés (glisser la pochette, appui long…)", { it.gestureHints }, { f, v -> f.copy(gestureHints = v) }),
            O("Quoi de neuf", "Après une mise à jour : la liste des nouveautés", { it.whatsNew }, { f, v -> f.copy(whatsNew = v) }),
            O("Mode simple", "Juste l'essentiel, sans les fonctions avancées", { it.simpleMode }, { f, v -> f.copy(simpleMode = v) }),
        )),
        Theme("Voiture", "Mode voiture ouvert", listOf(
            O("Musique qui accélère avec toi", "Mode voiture ouvert : tes sons du téléphone (pas Spotify) jouent jusqu'à 15 % plus vite quand tu roules vite, sans que les voix deviennent aiguës (utilise la position)", { it.speedTempo }, { f, v -> f.copy(speedTempo = v) }),
            O("Volume selon la vitesse", "Mode voiture ouvert : le volume monte un peu quand tu roules vite et redescend à l'arrêt (utilise la position)", { it.speedVolume }, { f, v -> f.copy(speedVolume = v) }),
            O("Commandes vocales", "Bouton micro en mode voiture et sur l'écran verrouillé : mets du Jok'Air, passe, plus de ça…", { it.voiceControl }, { f, v -> f.copy(voiceControl = v) }),
            O("Mains libres en voiture", "Mode voiture ouvert : Hush écoute en continu et réagit quand tu dis Hush… (utilise le micro et un peu plus de batterie)", { it.handsFree }, { f, v -> f.copy(handsFree = v) }),
        )),
        Theme("Muscu", "Le mode salle", listOf(
            O("Mode muscu", "Dans Outils : gros boutons, minuteur de repos entre les séries, compteur de séries", { it.gymMode }, { f, v -> f.copy(gymMode = v) }),
            O("Voix de fin de repos", "Une voix te dit quand reprendre (et « dix secondes » juste avant), la musique baisse le temps de la phrase", { it.gymVoice }, { f, v -> f.copy(gymVoice = v) }),
            O("Vibration de fin de repos", "Le téléphone vibre quand le repos est fini", { it.gymBuzz }, { f, v -> f.copy(gymBuzz = v) }),
            O("Zapper les sons calmes", "Pendant la séance, les sons tagués chill, triste ou lent sur Last.fm passent tout seuls (reviens en arrière pour en garder un)", { it.gymSkipCalm }, { f, v -> f.copy(gymSkipCalm = v) }),
            O("Musique plus basse pendant le repos", "Le volume baisse un peu pendant le repos et remonte quand tu reprends", { it.gymDuck }, { f, v -> f.copy(gymDuck = v) }),
            O("Écran allumé en mode muscu", "L'écran ne se met pas en veille tant que le mode muscu est ouvert", { it.gymScreenOn }, { f, v -> f.copy(gymScreenOn = v) }),
        )),
        Theme("Fichiers du téléphone", "", listOf(
            O("Fichiers locaux", "Lire les sons de ton téléphone dans Hush et les ranger en playlists", { it.localFiles }, { f, v -> f.copy(localFiles = v) }),
            O("Fondu entre fichiers locaux", "Le son local baisse doucement à la fin et monte au début du suivant", { it.localFade }, { f, v -> f.copy(localFade = v) }),
            O("Volume égalisé (locaux)", "Tes fichiers sonnent aussi fort les uns que les autres", { it.localNormalize }, { f, v -> f.copy(localNormalize = v) }),
            O("Pochette auto (locaux)", "Les fichiers sans pochette en reçoivent une trouvée sur Spotify", { it.autoLocalArt }, { f, v -> f.copy(autoLocalArt = v) }),
        )),
        Theme("Tes goûts", "Artistes suivis, concerts et sons masqués", listOf(
            O("Suivre des artistes", "Bouton Suivre sur la page d'un artiste, notif à chaque sortie", { it.follow }, { f, v -> f.copy(follow = v) }),
            O("Concerts près de chez toi", "Les dates de tes artistes, avec une notif pour les nouvelles en Île-de-France", { it.concerts }, { f, v -> f.copy(concerts = v) }),
            O("Setlists des concerts", "Les sons joués aux concerts de tes artistes, avec une notif après un concert", { it.setlists }, { f, v -> f.copy(setlists = v) }),
        )),
        Theme("Fun et découverte", "", listOf(
            O("Mode découverte", "Dans les Outils : des sons jamais écoutés, à garder ou jeter en glissant", { it.discover }, { f, v -> f.copy(discover = v) }),
            O("Récompenses", "De l'XP et des niveaux qui débloquent couleurs, icônes, effets…", { it.rewards }, { f, v -> f.copy(rewards = v) }),
            O("Crédits du son", "Producteurs, auteurs, année (MusicBrainz)", { it.credits }, { f, v -> f.copy(credits = v) }),
            O("Clip du son", "Ouvrir le clip sur YouTube", { it.clip }, { f, v -> f.copy(clip = v) }),
            O("Par où commencer", "Sur la page d'un artiste : ses 5 essentiels, ses albums dans l'ordre et ses sons avec des artistes que tu écoutes", { it.artistGuide }, { f, v -> f.copy(artistGuide = v) }),
            O("Discographie complète", "Sur la page d'un artiste : le % de ses sons que tu as écoutés", { it.discography }, { f, v -> f.copy(discography = v) }),
        )),
        Theme("Widgets et notifications", "", listOf(
            O("Notification enrichie", "Son en cours avec cœur, précédent, lecture, suivant", { it.richNotif }, { f, v -> f.copy(richNotif = v) }),
            O("Notif « Hush est actif »", "Quand rien ne joue, une notif garde Hush en vie. Sans elle, Hush reste actif grâce à l'accès aux notifications", { it.bgNotif }, { f, v -> f.copy(bgNotif = v) }),
            O("Style lecteur média", "La notif devient une vraie carte lecteur : grande pochette, barre de lecture, cœur et aléatoire", { it.mediaCard }, { f, v -> f.copy(mediaCard = v) }),
            O("Masquer le lecteur Spotify", "Garde seulement la notification de Hush (Spotify continue de jouer)", { it.hideSpotifyNotif }, { f, v -> f.copy(hideSpotifyNotif = v) }),
            O("Pastille en haut à gauche", "Le titre du son dans une pastille dans la barre d'état. Sur Samsung elle vient de la carte lecteur : la couper enlève aussi la grande carte (les boutons restent)", { it.statusPill }, { f, v -> f.copy(statusPill = v) }),
            O("Widget carré", "Pochette + lecture/pause, dans la liste des widgets", { it.squareWidget }, { f, v -> f.copy(squareWidget = v) }),
            O("Widget playlists", "Tes playlists en pochettes sur l'écran d'accueil, une touche pour lancer", { it.playlistWidget }, { f, v -> f.copy(playlistWidget = v) }),
            O("Widget stats", "Minutes du jour, série et son de la semaine", { it.statsWidget }, { f, v -> f.copy(statsWidget = v) }),
            O("Tuile Réglages rapides", "Une tuile Hush dans le volet Android : lecture / pause, ou ta dernière playlist", { it.qsTile }, { f, v -> f.copy(qsTile = v) }),
            O("Raccourcis sur l'icône", "Appui long sur l'icône de Hush : tes 4 dernières playlists", { it.iconShortcuts }, { f, v -> f.copy(iconShortcuts = v) }),
            O("Panneau latéral", "Une fine poignée au bord de l'écran, par-dessus tes applis : contrôles et tes 3 playlists. Cachée en paysage", { it.edgePanel }, { f, v -> f.copy(edgePanel = v) }, edgePanelHook),
            O("Rappel d'écoute", "Le soir : ta journée en musique et ta série", { it.reminder }, { f, v -> f.copy(reminder = v) }),
            O("Récap du dimanche", "Le dimanche à 20 h : ta semaine en musique", { it.weeklyRecap }, { f, v -> f.copy(weeklyRecap = v) }),
        )),
        Theme("Orbite", "Ton île sur le téléphone", listOf(
            O("Hush + Orbite", "Ton île Orbite reçoit directement le son en cours et pilote Hush (les suivant en double sont ignorés)", { it.orbiteBridge }, { f, v -> f.copy(orbiteBridge = v) }),
            O("Paroles dans Orbite", "La ligne de paroles en cours s'affiche sous ton île Orbite (Orbite 3.9.5 ou plus)", { it.orbiteLyrics }, { f, v -> f.copy(orbiteLyrics = v) }),
            O("Filtrer les sauts d'Orbite", "Les boutons de ton île marchent, mais quand elle envoie plusieurs suivant d'affilée (moins de 12 s entre deux) ou écran éteint, Hush les ignore", { it.ignoreOrbite }, { f, v -> f.copy(ignoreOrbite = v) }),
            O("Annuler les sauts fantômes", "Si une autre appli (souvent Orbite) fait sauter un son tout juste lancé, Hush revient dessus aussitôt", { it.undoGhost }, { f, v -> f.copy(undoGhost = v) }),
        )),
        Theme("Fiabilité", "Quand Spotify fait des siennes", listOf(
            O("Réessai automatique", "Si Spotify ne réagit pas à un bouton (pause, suivant…) au bout de 2 s, Hush renvoie la commande une fois", { it.autoRetry }, { f, v -> f.copy(autoRetry = v) }),
            O("Bloquer les sauts automatiques", "Écran éteint, si des suivant arrivent en rafale (3 d'affilée en moins de 20 s chacun), Hush les ignore une minute", { it.ghostGuard }, { f, v -> f.copy(ghostGuard = v) }),
            O("Passage propre au son suivant", "Coupe le son le temps que Hush lance le son suivant, pour ne pas entendre 1 s du son que Spotify aurait mis", { it.silentHandoff }, { f, v -> f.copy(silentHandoff = v) }),
            O("Corriger les mauvaises versions", "Si Spotify lance une autre version (slowed, live…), Hush relance la bonne", { it.fixVersions }, { f, v -> f.copy(fixVersions = v) }),
            O("Messages quand ça bloque", "Bandeau Pas de connexion en haut quand internet coupe", { it.clearStates }, { f, v -> f.copy(clearStates = v) }),
            O("Retour sans fausse sortie", "Sur l'Accueil, il faut faire retour deux fois pour quitter Hush", { it.safeBack }, { f, v -> f.copy(safeBack = v) }),
            O("Nouveau moteur", "Tes écoutes, notes et fichiers locaux rangés dans une vraie base de données (plus rapide, plus sûr)", { it.dbEngine }, { f, v -> f.copy(dbEngine = v) }),
            O("Économie de batterie", "Écran éteint, Hush surveille Spotify moins souvent (sauf en fin de son, pour les enchaînements)", { it.batterySaver }, { f, v -> f.copy(batterySaver = v) }),
            O("Économie de données", "En 4G/5G, les vignettes sont chargées en plus petit et les pochettes vidéo attendent le Wi-Fi", { it.dataSaver }, { f, v -> f.copy(dataSaver = v) }),
        )),
        Theme("Avancé", "", listOf(
            O("Mises à jour", "Hush te propose d'installer la nouvelle version dès qu'elle sort (vérifié à l'ouverture)", { it.autoUpdate }, { f, v -> f.copy(autoUpdate = v) }, autoUpdateHook),
            O("Mises à jour prêtes d'avance", "En Wi-Fi, la nouvelle version se télécharge en fond : Installer est immédiat", { it.prefetchUpdate }, { f, v -> f.copy(prefetchUpdate = v) }),
            O("Rapport après un plantage", "Si Hush plante, il te propose au lancement suivant de copier le rapport en un tap", { it.crashPrompt }, { f, v -> f.copy(crashPrompt = v) }),
            O("Sauvegarde auto", "Chaque jour dans Téléchargements/Hush", { it.autoBackup }, { f, v -> f.copy(autoBackup = v) }),
        )),
    )

    val all: List<O> by lazy { themes.flatMap { it.opts } + style }
}
