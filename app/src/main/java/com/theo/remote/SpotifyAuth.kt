package com.theo.remote

import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.net.Uri
import android.util.Base64
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder
import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Connexion à TON compte Spotify (OAuth « Authorization Code + PKCE », la méthode officielle).
 * Tu te connectes sur la vraie page de Spotify : Hush ne voit jamais ton mot de passe.
 * Spotify renvoie vers http://127.0.0.1:8888/callback, une adresse locale que Hush écoute
 * le temps de la connexion.
 */
object SpotifyAuth {

    const val REDIRECT_URI = "http://127.0.0.1:8888/callback"
    private const val PORT = 8888
    private const val SCOPES = "user-read-private user-library-read user-library-modify playlist-read-private playlist-read-collaborative " +
        "playlist-modify-private playlist-modify-public user-read-playback-state user-modify-playback-state user-read-currently-playing user-read-recently-played"
    private const val AUTHORIZE = "https://accounts.spotify.com/authorize"
    private const val TOKEN = "https://accounts.spotify.com/api/token"

    private var prefs: SharedPreferences? = null
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)

    private val _loggedIn = MutableStateFlow(false)
    val loggedIn: StateFlow<Boolean> = _loggedIn.asStateFlow()

    /** Message d'erreur de la dernière tentative de connexion (null si tout va bien). */
    private val _error = MutableStateFlow<String?>(null)
    val error: StateFlow<String?> = _error.asStateFlow()

    /** Le compte a-t-il donné le droit de modifier tes playlists ? */
    private val _canWrite = MutableStateFlow(false)
    val canWrite: StateFlow<Boolean> = _canWrite.asStateFlow()

    fun init(context: Context) {
        if (prefs != null) return
        val p = context.applicationContext.getSharedPreferences("hush_auth_spotify", Context.MODE_PRIVATE)
        prefs = p
        _loggedIn.value = p.getString("refresh", null) != null || p.getString("access", null) != null
        _canWrite.value = p.getString("scopes", "")!!.contains("playlist-modify")
    }

    fun login(context: Context) {
        val p = prefs ?: return
        _error.value = null
        if (BuildConfig.SPOTIFY_CLIENT_ID.isBlank()) {
            _error.value = "Identifiant Spotify manquant : ajoute le secret SPOTIFY_CLIENT_ID sur GitHub"
            return
        }
        val verifier = randomUrlSafe(64)
        val challenge = b64url(MessageDigest.getInstance("SHA-256").digest(verifier.toByteArray()))
        val state = randomUrlSafe(16)
        p.edit().putString("verifier", verifier).putString("state", state).apply()
        val url = AUTHORIZE +
            "?response_type=code" +
            "&client_id=${enc(BuildConfig.SPOTIFY_CLIENT_ID)}" +
            "&redirect_uri=${enc(REDIRECT_URI)}" +
            "&scope=${enc(SCOPES)}" +
            "&code_challenge_method=S256" +
            "&code_challenge=$challenge" +
            "&state=$state"
        listenLoopback(context.applicationContext)
        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
    }

    fun logout() {
        prefs?.edit()?.clear()?.apply()
        _loggedIn.value = false
        _canWrite.value = false
    }

    private var server: java.net.ServerSocket? = null

    /** Attend la réponse de Spotify sur l'adresse locale, puis affiche « c'est bon » dans le navigateur. */
    private fun listenLoopback(app: Context) {
        runCatching { server?.close() }
        val ss = runCatching { java.net.ServerSocket(PORT, 4, java.net.InetAddress.getByName("127.0.0.1")) }.getOrNull()
            ?: run { _error.value = "Impossible d'attendre la réponse de Spotify (port $PORT occupé), réessaie"; return }
        server = ss
        Thread {
            try {
                ss.soTimeout = 5 * 60_000
                repeat(6) {
                    ss.accept().use { sock ->
                        sock.soTimeout = 5000
                        val line = runCatching { sock.getInputStream().bufferedReader().readLine() }.getOrNull().orEmpty()
                        val path = line.split(" ").getOrNull(1).orEmpty()
                        if (!path.startsWith("/callback")) return@use
                        val ok = !path.contains("error=")
                        val html = "<html><head><meta name='viewport' content='width=device-width'></head>" +
                            "<body style='background:#000;color:#fff;font-family:sans-serif;text-align:center;padding-top:30vh'>" +
                            "<h2>${if (ok) "Hush est connecté à Spotify" else "Connexion refusée"}</h2><p>Tu peux revenir dans Hush.</p></body></html>"
                        val bytes = html.toByteArray()
                        val out = sock.getOutputStream()
                        out.write("HTTP/1.1 200 OK\r\nContent-Type: text/html; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray())
                        out.write(bytes); out.flush()
                        android.os.Handler(android.os.Looper.getMainLooper()).post {
                            handleRedirect(Uri.parse("http://127.0.0.1:$PORT$path"))
                            runCatching {
                                app.packageManager.getLaunchIntentForPackage(app.packageName)?.let {
                                    app.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT))
                                }
                            }
                        }
                        throw java.io.EOFException("fini") // une seule réponse suffit
                    }
                }
            } catch (_: Exception) {
            } finally {
                runCatching { ss.close() }
                if (server === ss) server = null
            }
        }.start()
    }

    private fun handleRedirect(uri: Uri) {
        val p = prefs ?: return
        val err = uri.getQueryParameter("error")
        if (err != null) {
            _error.value = if (err == "access_denied") "Connexion annulée" else "Connexion refusée par Spotify : $err"
            return
        }
        val code = uri.getQueryParameter("code") ?: return
        if (uri.getQueryParameter("state") != p.getString("state", null)) {
            _error.value = "Réponse de connexion inattendue, réessaie."
            return
        }
        val verifier = p.getString("verifier", null) ?: return
        scope.launch {
            try {
                val body = "grant_type=authorization_code" +
                    "&client_id=${enc(BuildConfig.SPOTIFY_CLIENT_ID)}" +
                    "&code=${enc(code)}" +
                    "&redirect_uri=${enc(REDIRECT_URI)}" +
                    "&code_verifier=${enc(verifier)}"
                saveTokens(postToken(body), initial = true)
                p.edit().remove("verifier").remove("state").apply()
                _loggedIn.value = true
            } catch (e: Exception) {
                _error.value = e.message ?: "Échec de la connexion"
            }
        }
    }

    /** Jeton valide, rafraîchi tout seul quand il expire. */
    suspend fun accessToken(): String {
        val p = prefs ?: throw MusicApi.ApiException("Pas connecté")
        val access = p.getString("access", null)
        if (access != null && System.currentTimeMillis() < p.getLong("expires", 0)) return access
        val refresh = p.getString("refresh", null) ?: run {
            logout()
            throw MusicApi.ApiException("Connexion expirée, reconnecte ton compte")
        }
        return try {
            val body = "grant_type=refresh_token" +
                "&client_id=${enc(BuildConfig.SPOTIFY_CLIENT_ID)}" +
                "&refresh_token=${enc(refresh)}"
            saveTokens(postToken(body))
            p.getString("access", null)!!
        } catch (e: Exception) {
            logout()
            throw MusicApi.ApiException("Connexion expirée, reconnecte ton compte")
        }
    }

    /** Les droits que ton compte a donnés à Hush. */
    fun scopes(): String = prefs?.getString("scopes", "") ?: ""

    fun invalidate() {
        prefs?.edit()?.putLong("expires", 0)?.apply()
    }

    private fun saveTokens(j: JSONObject, initial: Boolean = false) {
        val p = prefs ?: return
        val e = p.edit()
            .putString("access", j.getString("access_token"))
            .putLong("expires", System.currentTimeMillis() + (j.optLong("expires_in", 3600) - 60) * 1000)
        j.optString("refresh_token").takeIf { it.isNotBlank() }?.let { e.putString("refresh", it) }
        val granted = j.optString("scope").ifBlank { if (initial) SCOPES else p.getString("scopes", "")!! }
        e.putString("scopes", granted)
        e.apply()
        _canWrite.value = granted.contains("playlist-modify")
    }

    private suspend fun postToken(form: String): JSONObject = withContext(Dispatchers.IO) {
        val c = URL(TOKEN).openConnection() as HttpURLConnection
        c.requestMethod = "POST"
        c.doOutput = true
        c.setRequestProperty("Content-Type", "application/x-www-form-urlencoded")
        c.connectTimeout = 10_000
        c.readTimeout = 15_000
        c.outputStream.use { it.write(form.toByteArray()) }
        val code = c.responseCode
        val body = (if (code in 200..299) c.inputStream else c.errorStream)?.bufferedReader()?.readText().orEmpty()
        if (code !in 200..299) throw MusicApi.ApiException("Spotify a refusé la connexion ($code) ${body.take(160)}")
        JSONObject(body)
    }

    private fun randomUrlSafe(bytes: Int): String {
        val b = ByteArray(bytes)
        SecureRandom().nextBytes(b)
        return b64url(b)
    }

    private fun b64url(b: ByteArray) = Base64.encodeToString(b, Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
