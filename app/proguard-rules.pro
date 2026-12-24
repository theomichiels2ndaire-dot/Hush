# Hush — règles R8
# Les sessions média et les actions Spotify passent par des noms de classes système : on garde le support compat.
-keep class android.support.v4.media.** { *; }
-keep class androidx.media.** { *; }
# Widget (Glance) : actions appelées par réflexion
-keep class * extends androidx.glance.appwidget.action.ActionCallback { *; }
-keep class * extends androidx.glance.appwidget.GlanceAppWidgetReceiver { *; }
-dontwarn org.jetbrains.annotations.**

# Kit Spotify App Remote : ses modèles passent par Gson (noms de champs à garder)
-keep class com.spotify.** { *; }
-dontwarn com.spotify.**
-keep class com.google.gson.** { *; }
-keepattributes Signature, *Annotation*

# R8 8.7 fusionnait deux lambdas de la file d'attente en une seule classe avec un code que le téléphone
# refuse (VerifyError au moment d'ouvrir la file). On les garde séparées.
-keep,allowobfuscation,allowoptimization,allowshrinking class com.theo.remote.ui.PlayerQueueKt$QueueOverlay$** { *; }
