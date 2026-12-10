package com.theo.remote.ui

import androidx.compose.animation.togetherWith

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.Uri
import android.os.Build
import android.os.PowerManager
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import com.theo.remote.BuildConfig
import com.theo.remote.CrashLog
import com.theo.remote.Diag
import com.theo.remote.Features
import com.theo.remote.HushService
import com.theo.remote.SpotifyAuth
import com.theo.remote.Player
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

// ================================================================ bulles d'aide

/** Les gestes cachés, expliqués une seule fois chacun. */
object Hints {
    private var seen: MutableSet<String>? = null
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("hush_hints", Context.MODE_PRIVATE)

    fun shouldShow(ctx: Context, id: String): Boolean {
        if (!Features.flags.value.gestureHints) return false
        val s = seen ?: prefs(ctx).getStringSet("seen", emptySet())!!.toMutableSet().also { seen = it }
        return id !in s
    }

    fun markSeen(ctx: Context, id: String) {
        val s = seen ?: prefs(ctx).getStringSet("seen", emptySet())!!.toMutableSet().also { seen = it }
        if (s.add(id)) prefs(ctx).edit().putStringSet("seen", s.toSet()).apply()
    }

    /** Pour les Réglages : tout remontrer. */
    fun reset(ctx: Context) { seen = mutableSetOf(); prefs(ctx).edit().remove("seen").apply() }
}

/** Petite bulle qui explique un geste, montrée une fois (disparaît seule ou en la touchant). */
@Composable
fun HintBubble(id: String, text: String, modifier: Modifier = Modifier, delayMs: Long = 900) {
    val ctx = LocalContext.current
    var show by remember(id) { mutableStateOf(false) }
    LaunchedEffect(id) {
        if (!Hints.shouldShow(ctx, id)) return@LaunchedEffect
        delay(delayMs)
        show = true
        Hints.markSeen(ctx, id)
        delay(7000)
        show = false
    }
    AnimatedVisibility(visible = show, enter = fadeIn() + slideInVertically { it / 3 }, exit = fadeOut(), modifier = modifier) {
        Row(
            Modifier.padding(8.dp).clip(Rounded(14)).background(Txt).clickable { show = false }
                .padding(start = 14.dp, end = 10.dp, top = 10.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(text, color = Ink, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, lineHeight = 18.sp, modifier = Modifier.weight(1f, fill = false))
            Spacer(Modifier.width(8.dp))
            Icon(HI.Close, contentDescription = "Fermer l'aide", tint = Ink.copy(alpha = 0.6f), modifier = Modifier.size(16.dp))
        }
    }
}

// ================================================================ vérification au premier lancement

private fun openSafe(ctx: Context, i: Intent) {
    runCatching { ctx.startActivity(i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }.onFailure {
        runCatching { ctx.startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.parse("package:" + ctx.packageName)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
    }
}


/** Faut-il montrer le premier lancement ? La toute première fois, et tant que l'indispensable manque. */
object SetupGate {
    private val _open = MutableStateFlow(false)
    val open: StateFlow<Boolean> = _open
    private fun prefs(ctx: Context) = ctx.applicationContext.getSharedPreferences("hush_setup", Context.MODE_PRIVATE)

    fun evaluate(ctx: Context) {
        val done = prefs(ctx).getBoolean("onboarded", false)
        val spotify = ctx.packageManager.getLaunchIntentForPackage(Player.MUSIC_PACKAGE) != null
        val missing = !Player.hasPermission(ctx) || !spotify
        if (!done || missing) _open.value = true
    }

    fun show() { _open.value = true }
    fun close(ctx: Context) { prefs(ctx).edit().putBoolean("onboarded", true).putBoolean("done", true).apply(); _open.value = false }
}

/** Les étapes du premier lancement (celles déjà faites sont sautées). */
private enum class Step { Welcome, App, Account, Access, Notifs, Ready }

/**
 * Le premier lancement : une étape à la fois, en plein écran.
 * Bienvenue → l'appli Spotify → ton compte → l'accès aux notifications → les notifications de Hush → prêt.
 */
@Composable
fun SetupScreen() {
    val ctx = LocalContext.current
    val open by SetupGate.open.collectAsState()
    LaunchedEffect(Unit) { SetupGate.evaluate(ctx) }
    if (!open) return

    // l'état réel du téléphone, relu régulièrement (on revient des Réglages d'Android, de Spotify…)
    var tick by remember { mutableIntStateOf(0) }
    LaunchedEffect(Unit) { while (true) { delay(800); tick++ } }
    val loggedIn by SpotifyAuth.loggedIn.collectAsState()
    val authError by SpotifyAuth.error.collectAsState()
    val hasApp = remember(tick) { ctx.packageManager.getLaunchIntentForPackage(Player.MUSIC_PACKAGE) != null }
    val hasAccess = remember(tick) { Player.hasPermission(ctx) }
    val notifsOk = remember(tick) { NotificationManagerCompat.from(ctx).areNotificationsEnabled() }
    val notifAsk = androidx.activity.compose.rememberLauncherForActivityResult(androidx.activity.result.contract.ActivityResultContracts.RequestPermission()) { tick++ }

    var step by remember { mutableStateOf(Step.Welcome) }
    var skippedAccount by remember { mutableStateOf(false) }
    var skippedNotifs by remember { mutableStateOf(false) }
    fun done(s: Step) = when (s) {
        Step.Welcome -> false
        Step.App -> hasApp
        Step.Account -> loggedIn || skippedAccount
        Step.Access -> hasAccess
        Step.Notifs -> notifsOk || skippedNotifs
        Step.Ready -> false
    }
    fun next() {
        var n = Step.entries.getOrNull(step.ordinal + 1) ?: return SetupGate.close(ctx)
        while (n != Step.Ready && done(n)) n = Step.entries[n.ordinal + 1]
        step = n
    }
    // l'étape en cours vient d'être réglée (installation, connexion, autorisation) : on avance tout seul
    LaunchedEffect(step, hasApp, loggedIn, hasAccess, notifsOk) {
        if (step != Step.Welcome && step != Step.Ready && done(step)) { delay(450); next() }
    }
    BackHandler {
        val prev = Step.entries.getOrNull(step.ordinal - 1)
        if (prev != null && step != Step.Ready) step = prev else SetupGate.close(ctx)
    }

    val I = androidx.compose.material.icons.Icons.Rounded
    Box(Modifier.fillMaxSize().background(Ink).clickable(enabled = false) {}) {
        Column(
            Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding().padding(horizontal = 26.dp, vertical = 20.dp),
        ) {
            // avancement : un point par étape
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally)) {
                Step.entries.forEach { s ->
                    val on = s.ordinal <= step.ordinal
                    Box(Modifier.height(4.dp).width(if (s == step) 22.dp else 10.dp).clip(RoundPill).background(if (on) Txt else Color.White.copy(alpha = 0.18f)))
                }
            }
            androidx.compose.animation.AnimatedContent(
                targetState = step,
                transitionSpec = {
                    (fadeIn(androidx.compose.animation.core.tween(220)) + androidx.compose.animation.slideInHorizontally(androidx.compose.animation.core.tween(260)) { it / 6 }) togetherWith
                        fadeOut(androidx.compose.animation.core.tween(160))
                },
                modifier = Modifier.weight(1f).fillMaxWidth(),
                label = "onboarding",
            ) { s ->
                when (s) {
                    Step.Welcome -> OnboardPage(
                        icon = I.GraphicEq, title = "Hush",
                        text = "Ta télécommande pour Spotify, avec ton propre design : lecteur, playlists, recherche, paroles, mode voiture, basses et étoiles.\n\nOn règle tout en une minute.",
                        primary = "Commencer", onPrimary = { next() },
                    )
                    Step.App -> OnboardPage(
                        icon = I.MusicNote, title = "L'appli Spotify",
                        text = "Spotify joue la musique en fond, Hush le pilote. Installe Spotify et connecte-toi avec ton compte Premium.",
                        primary = if (hasApp) "C'est fait" else "Installer Spotify",
                        onPrimary = { if (hasApp) next() else openSafe(ctx, Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=${Player.MUSIC_PACKAGE}"))) },
                    )
                    Step.Account -> OnboardPage(
                        icon = I.AccountCircle, title = "Ton compte Spotify",
                        text = "Pour retrouver tes playlists, tes titres likés et lancer la musique au bon son. Tu te connectes sur la page officielle de Spotify : Hush ne voit jamais ton mot de passe.",
                        primary = "Se connecter à Spotify", onPrimary = { SpotifyAuth.login(ctx) },
                        secondary = "Plus tard", onSecondary = { skippedAccount = true; next() },
                        error = authError,
                    )
                    Step.Access -> OnboardPage(
                        icon = I.NotificationsActive, title = "Accès aux notifications",
                        text = "C'est comme ça que Hush voit ce que joue Spotify et le pilote (pochette, titre, suivant…). Dans la liste qui s'ouvre, active Hush, puis reviens ici.",
                        primary = "Autoriser", onPrimary = { openSafe(ctx, Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)) },
                    )
                    Step.Notifs -> OnboardPage(
                        icon = I.Notifications, title = "Les notifications de Hush",
                        text = "Pour la carte de lecture sur l'écran verrouillé et te prévenir des mises à jour.",
                        primary = "Autoriser",
                        onPrimary = {
                            if (Build.VERSION.SDK_INT >= 33) notifAsk.launch(android.Manifest.permission.POST_NOTIFICATIONS)
                            else openSafe(ctx, Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).putExtra(Settings.EXTRA_APP_PACKAGE, ctx.packageName))
                        },
                        secondary = "Plus tard", onSecondary = { skippedNotifs = true; next() },
                    )
                    Step.Ready -> OnboardPage(
                        icon = I.Check, title = "C'est prêt",
                        text = "Lance un son dans Hush ou dans Spotify.\n\n• Glisse le mini-lecteur pour passer au suivant\n• Touche le bouton basses pour monter d'un cran\n• Maintiens les étoiles et glisse pour noter",
                        primary = "C'est parti", onPrimary = { SetupGate.close(ctx) },
                    )
                }
            }
        }
    }
}

@Composable
private fun OnboardPage(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    text: String,
    primary: String,
    onPrimary: () -> Unit,
    secondary: String? = null,
    onSecondary: () -> Unit = {},
    error: String? = null,
) {
    // refonte : icône dans un carré de la couleur d'accent, bouton principal de la même couleur
    val refonte = Features.flags.collectAsState().value.refonte
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.Center) {
        Box(
            Modifier.size(84.dp).clip(if (refonte) androidx.compose.foundation.shape.RoundedCornerShape(24.dp) else RoundPill)
                .background(if (refonte) Ok else Color.White.copy(alpha = 0.08f)),
            contentAlignment = Alignment.Center,
        ) { Icon(icon, contentDescription = null, tint = if (refonte) Color(0xFF0A0A0C) else Txt, modifier = Modifier.size(42.dp)) }
        Spacer(Modifier.height(26.dp))
        Text(title, color = Txt, fontSize = if (refonte) 34.sp else 32.sp, fontWeight = if (refonte) FontWeight.ExtraBold else FontWeight.Black, lineHeight = if (refonte) 40.sp else 36.sp, letterSpacing = if (refonte) (-0.7).sp else androidx.compose.ui.unit.TextUnit.Unspecified)
        Spacer(Modifier.height(12.dp))
        Text(text, color = Txt2, fontSize = 16.sp, lineHeight = 23.sp)
        if (error != null) {
            Spacer(Modifier.height(12.dp))
            Text(error, color = Ko, fontSize = 14.sp, lineHeight = 19.sp)
        }
        Spacer(Modifier.height(30.dp))
        Box(
            Modifier.fillMaxWidth().height(if (refonte) 56.dp else 54.dp).clip(RoundPill).background(if (refonte) Ok else Txt).bounceClick(onClick = onPrimary),
            contentAlignment = Alignment.Center,
        ) { Text(primary, color = if (refonte) Color(0xFF0A0A0C) else Ink, fontSize = if (refonte) 17.sp else 16.sp, fontWeight = if (refonte) FontWeight.Bold else FontWeight.ExtraBold) }
        if (secondary != null) {
            Spacer(Modifier.height(10.dp))
            Box(
                Modifier.fillMaxWidth().height(48.dp).clip(RoundPill).bounceClick(pressedScale = 0.97f, onClick = onSecondary),
                contentAlignment = Alignment.Center,
            ) { Text(secondary, color = Txt2, fontSize = 15.sp, fontWeight = FontWeight.Bold) }
        }
    }
}

// ================================================================ signaler un problème

/** Le rapport à copier / envoyer : version, téléphone, état, derniers événements et plantages. */
fun buildReport(ctx: Context): String {
    val st = Player.state.value
    val f = Features.flags.value
    val fmt = java.text.SimpleDateFormat("dd/MM HH:mm:ss", java.util.Locale.FRANCE)
    val sb = StringBuilder()
    sb.appendLine("=== Rapport Hush ===")
    sb.appendLine("Version : ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})")
    sb.appendLine("Téléphone : ${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}")
    sb.appendLine("Accès notifs : ${Player.hasPermission(ctx)} · Spotify branché : ${st.connected} · Compte : ${SpotifyAuth.loggedIn.value}")
    sb.appendLine("Service : ${HushService.running} · Internet : ${Net.online.value}")
    sb.appendLine("Options : simple=${f.simpleMode} verre=${f.glassPlayer} formesNettes=${f.crispShapes} 3onglets=${f.threeTabs}")
    sb.appendLine("3.0 : moteur=${f.dbEngine} (${com.theo.remote.HushDb.playCount()} écoutes en base) dj=${f.djHush} unifiée=${f.unifiedLibrary} look=${f.look} police=${f.font} icône=${f.appIcon}")
    sb.appendLine()
    // combien Spotify met à réagir à chaque bouton (du plus lent au plus rapide)
    val speed = com.theo.remote.Speed.report()
    if (speed.isNotEmpty()) {
        sb.appendLine("--- Vitesse ---")
        speed.forEach { sb.appendLine(it) }
        run {
            val ts = Player.state.value
            val i = ts.queue.indexOfFirst { it.id == ts.activeQueueId }
            sb.appendLine("File de Spotify : ${ts.queue.size} sons visibles" + (if (i >= 0) " · en cours n°${i + 1}" else "") + " · profil ${com.theo.remote.Features.profile.value.label}")
        }
        sb.appendLine("Aperçu du suivant : juste ${com.theo.remote.NextPreview.hit} · faux ${com.theo.remote.NextPreview.miss} · pas deviné ${com.theo.remote.NextPreview.noGuess} · sans pochette ${com.theo.remote.NextPreview.noCover}")
        sb.appendLine("Effets : ${com.theo.remote.AudioFx.describe()}")
        sb.appendLine("Lien direct Spotify : ${com.theo.remote.SpotifyLink.status}")
        sb.appendLine("Lecture : enchaîner par Hush=${f.hushChain} · aléatoire malin=${f.smartShuffle} · retour direct=${f.nativeResume} · Ma musique par Spotify=${f.favNative} · sauts fantômes=${f.undoGhost}")
        sb.appendLine("Qui enchaîne : file Hush=${com.theo.remote.MixQueue.active} (reste ${com.theo.remote.MixQueue.remaining()}) · suite gardée=${Player.context.value.size} · À suivre=${Player.upNext.value.size} · DJ=${com.theo.remote.DjHush.state.value.on}")
        sb.appendLine()
    }
    // ce que Hush a fait juste avant (lancements, retours dans la playlist, rattrapages…)
    if (Player.logs.value.isNotEmpty()) {
        sb.appendLine("--- Journal ---")
        Player.logs.value.take(30).forEach { sb.appendLine(it) }
        sb.appendLine()
    }
    sb.appendLine("--- Derniers événements ---")
    Diag.events.value.takeLast(40).asReversed().forEach { e -> sb.appendLine("${fmt.format(java.util.Date(e.at))} · ${e.kind.name} · ${e.detail}") }
    val crashes = runCatching { CrashLog.list() }.getOrDefault(emptyList())
    if (crashes.isNotEmpty()) {
        sb.appendLine()
        sb.appendLine("--- Plantages ---")
        crashes.take(2).forEach { c -> sb.appendLine(fmt.format(java.util.Date(c.at))); sb.appendLine(c.text.lineSequence().take(25).joinToString("\n")) }
    }
    return sb.toString()
}

/** Carte des Réglages : décrire le souci, copier ou envoyer le rapport. */
@Composable
fun ReportCard() {
    val ctx = LocalContext.current
    Column(Modifier.fillMaxWidth().clip(Rounded(20)).background(Color.White.copy(alpha = 0.06f)).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text("Signaler un problème", color = Txt, fontSize = 17.sp, fontWeight = FontWeight.Bold)
        Text("Prépare un rapport avec la version, l'état de Hush et les derniers événements. Colle-le à Claude ou envoie-le.", color = Txt2, fontSize = 13.sp, lineHeight = 18.sp)
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            PillButton("Copier") {
                val cm = ctx.getSystemService(ClipboardManager::class.java)
                cm?.setPrimaryClip(ClipData.newPlainText("Rapport Hush", buildReport(ctx)))
                Player.showToast("Rapport copié")
            }
            PillButton("Envoyer", filled = false) {
                val i = Intent(Intent.ACTION_SEND).setType("text/plain")
                    .putExtra(Intent.EXTRA_SUBJECT, "Rapport Hush ${BuildConfig.VERSION_NAME}")
                    .putExtra(Intent.EXTRA_TEXT, buildReport(ctx))
                ctx.startActivity(Intent.createChooser(i, "Envoyer le rapport").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
            }
        }
        PillButton("Revoir la vérification de départ", filled = false) { SetupGate.show() }
    }
}

// ================================================================ quoi de neuf

/** Fiche « Quoi de neuf » après une mise à jour. */
@Composable
fun WhatsNewHost() {
    val ctx = LocalContext.current
    LaunchedEffect(Unit) { com.theo.remote.WhatsNew.check(ctx) }
    val notes by com.theo.remote.WhatsNew.notes.collectAsState()
    if (notes.isEmpty()) return
    BackHandler { com.theo.remote.WhatsNew.dismiss() }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable { com.theo.remote.WhatsNew.dismiss() })
        GlassPlate(
            Rounded(30), 30.dp,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(10.dp).fillMaxWidth(),
        ) {
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp).verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Quoi de neuf", color = Txt, fontSize = 26.sp, fontWeight = FontWeight.Black)
                notes.forEach { n ->
                    Text("Hush ${n.version}", color = Txt2, fontSize = 13.sp, fontWeight = FontWeight.Bold)
                    n.lines.forEach { l ->
                        Row {
                            Text("•", color = Txt2, fontSize = 15.sp)
                            Spacer(Modifier.width(8.dp))
                            Text(l, color = Txt, fontSize = 15.sp, lineHeight = 21.sp)
                        }
                    }
                }
                Spacer(Modifier.height(4.dp))
                PillButton("Compris") { com.theo.remote.WhatsNew.dismiss() }
            }
        }
    }
}

/**
 * Hush a planté la dernière fois : au lancement suivant, une carte propose de copier le rapport
 * (à coller à Claude) ou de l'envoyer, en un tap. Une seule fois par plantage.
 */
@Composable
fun CrashPromptHost() {
    val ctx = LocalContext.current
    if (!Features.flags.collectAsState().value.crashPrompt) return
    val notes by com.theo.remote.WhatsNew.notes.collectAsState()
    var crash by remember { mutableStateOf<CrashLog.Crash?>(null) }
    LaunchedEffect(Unit) {
        val p = ctx.getSharedPreferences("hush_crash", Context.MODE_PRIVATE)
        val last = CrashLog.list().maxByOrNull { it.at }
        if (!p.contains("seen")) { p.edit().putLong("seen", last?.at ?: 0L).apply(); return@LaunchedEffect }
        if (last != null && last.at > p.getLong("seen", 0L)) crash = last
    }
    val c = crash ?: return
    if (notes.isNotEmpty()) return // « Quoi de neuf » d'abord
    fun done() {
        ctx.getSharedPreferences("hush_crash", Context.MODE_PRIVATE).edit().putLong("seen", c.at).apply()
        crash = null
    }
    BackHandler { done() }
    Box(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.45f)).clickable { done() })
        GlassPlate(
            Rounded(30), 30.dp,
            Modifier.align(Alignment.BottomCenter).navigationBarsPadding().padding(10.dp).fillMaxWidth(),
        ) {
            Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Hush a planté", color = Txt, fontSize = 26.sp, fontWeight = FontWeight.Black)
                Text("Copie le rapport et colle-le à Claude : la cause sera trouvée bien plus vite.", color = Txt2, fontSize = 15.sp, lineHeight = 21.sp)
                Text(c.title, color = Txt3, fontSize = 12.sp, maxLines = 2)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PillButton("Copier le rapport") {
                        ctx.getSystemService(ClipboardManager::class.java)?.setPrimaryClip(ClipData.newPlainText("Rapport Hush", buildReport(ctx)))
                        Player.showToast("Rapport copié")
                        done()
                    }
                    PillButton("Envoyer", filled = false) {
                        val i = Intent(Intent.ACTION_SEND).setType("text/plain")
                            .putExtra(Intent.EXTRA_SUBJECT, "Plantage Hush ${BuildConfig.VERSION_NAME}")
                            .putExtra(Intent.EXTRA_TEXT, buildReport(ctx))
                        ctx.startActivity(Intent.createChooser(i, "Envoyer le rapport").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
                        done()
                    }
                }
                Text("Plus tard", color = Txt2, fontSize = 13.sp, fontWeight = FontWeight.Bold,
                    modifier = Modifier.clip(Rounded(8)).bounceClick(pressedScale = 0.95f) { done() }.padding(horizontal = 4.dp, vertical = 6.dp))
            }
        }
    }
}

