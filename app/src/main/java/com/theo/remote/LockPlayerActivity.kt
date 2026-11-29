package com.theo.remote

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.Color
import android.os.Build
import android.os.Bundle
import android.provider.Settings
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme

/**
 * Écran verrouillé Hush (4.0) : quand tu allumes l'écran pendant que la musique joue,
 * le lecteur Hush s'affiche par-dessus le verrouillage (seulement si le téléphone est verrouillé :
 * jamais pendant une partie). Glisser vers le haut ou « Déverrouiller » rend la main au téléphone.
 */
class LockPlayerActivity : ComponentActivity() {
    private val unlocked = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) { finish() }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (Build.VERSION.SDK_INT >= 27) setShowWhenLocked(true)
        else window.addFlags(WindowManager.LayoutParams.FLAG_SHOW_WHEN_LOCKED)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        // déverrouillé (empreinte, code…) : on s'efface
        runCatching {
            if (Build.VERSION.SDK_INT >= 33) registerReceiver(unlocked, IntentFilter(Intent.ACTION_USER_PRESENT), Context.RECEIVER_NOT_EXPORTED)
            else registerReceiver(unlocked, IntentFilter(Intent.ACTION_USER_PRESENT))
        }
        setContent {
            MaterialTheme(colorScheme = darkColorScheme()) {
                com.theo.remote.ui.LockPlayerScreen(onUnlock = { unlock() }, onClose = { finish() })
            }
        }
    }

    override fun onResume() { super.onResume(); HandWave.start(this) }
    override fun onPause() { HandWave.stop(); super.onPause() }

    private fun unlock() {
        val km = getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
        if (Build.VERSION.SDK_INT >= 26 && km.isKeyguardLocked) {
            km.requestDismissKeyguard(this, object : KeyguardManager.KeyguardDismissCallback() {
                override fun onDismissSucceeded() { finish() }
            })
        } else finish()
    }

    override fun onDestroy() {
        runCatching { unregisterReceiver(unlocked) }
        super.onDestroy()
    }

    companion object {
        /** Peut-on s'afficher tout seul ? (Android demande « Afficher par-dessus les autres applis ».) */
        fun allowed(ctx: Context) = Settings.canDrawOverlays(ctx)

        /** Écran allumé : on montre le lecteur si le téléphone est verrouillé et que ça joue. */
        fun maybeShow(ctx: Context) {
            if (!Features.flags.value.lockPlayer || !allowed(ctx)) return
            val km = ctx.getSystemService(Context.KEYGUARD_SERVICE) as KeyguardManager
            if (!km.isKeyguardLocked) return
            val s = TidalRemote.state.value
            if (!s.isPlaying || s.track == null) return
            runCatching {
                ctx.startActivity(
                    Intent(ctx, LockPlayerActivity::class.java)
                        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_NO_USER_ACTION or Intent.FLAG_ACTIVITY_EXCLUDE_FROM_RECENTS),
                )
            }
        }
    }
}
