// R8 plus récent que celui d'AGP 8.7 : l'ancien produisait du code refusé par Android (VerifyError dans la file d'attente)
buildscript {
    repositories { google() }
    dependencies { classpath("com.android.tools:r8:8.13.25") }
}

plugins {
    id("com.android.application") version "8.7.2" apply false
    id("org.jetbrains.kotlin.android") version "2.0.21" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" apply false
}
