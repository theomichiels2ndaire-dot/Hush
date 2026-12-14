import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    lint {
        abortOnError = false
        checkReleaseBuilds = false
        xmlReport = true
        textReport = true
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        // captures d'écran des écrans (Robolectric) : il faut les ressources, dont la police
        unitTests.isIncludeAndroidResources = true
    }
    namespace = "com.theo.remote"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.theo.hush"
        minSdk = 26
        targetSdk = 35
        // numéro de version donné par GitHub (1.N) ; en local : 1.0
        val run = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
        versionCode = if (run != null) 100 + run else 10
        // nom lisible : 6.1, 6.2… (la refonte = Hush 6) ; le numéro de build reste dans versionCode
        versionName = when {
            run == null -> "7.0"
            run >= 208 -> "7.${run - 208}" // Hush 7 : le grand ménage
            run > 145 -> "6.${run - 145}"
            else -> "6.0"
        }
        // Hush 7 : le téléphone de Theo est en arm64, inutile d'embarquer les 3 autres processeurs (-45 Mo)
        ndk { abiFilters += listOf("arm64-v8a") }

        // Identifiant de l'appli Spotify, lu depuis local.properties (fichier local, jamais partagé)
        val local = Properties().apply {
            val f = rootProject.file("local.properties")
            if (f.exists()) f.inputStream().use { load(it) }
        }
        // Spotify (connexion PKCE : juste l'identifiant, pas de secret)
        buildConfigField("String", "SPOTIFY_CLIENT_ID", "\"${local.getProperty("spotify.clientId", "")}\"")
    }

    // Sur GitHub : on signe avec la clé de l'Android Studio de Theo (déchiffrée par la compilation),
    // sinon Android refuse d'installer la mise à jour par-dessus.
    signingConfigs {
        getByName("debug") {
            System.getenv("HUSH_KEYSTORE")?.let { path ->
                storeFile = file(path)
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
    }

    buildTypes {
        // La version installée depuis Android Studio est optimisée (R8, non déboguable) :
        // en mode « debug » classique, Compose est nettement plus lent et l'appli rame.
        debug {
            isDebuggable = false
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = signingConfigs.getByName("debug")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions {
        jvmTarget = "17"
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    // kit officiel Spotify « App Remote » (Apache 2.0) : réveille et pilote l'appli Spotify en fond
    implementation(files("libs/spotify-app-remote-release-0.8.0.aar"))
    implementation("com.google.code.gson:gson:2.10.1")
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.3")

    implementation(platform("androidx.compose:compose-bom:2024.10.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("io.coil-kt:coil-compose:2.7.0")
    implementation("androidx.palette:palette-ktx:1.0.0")
    implementation("androidx.media:media:1.7.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    // démarrage plus rapide : le profil de démarrage est installé avec l'appli
    implementation("androidx.profileinstaller:profileinstaller:1.3.1")
    implementation("androidx.glance:glance-appwidget:1.1.1")
    implementation("com.google.zxing:core:3.5.3")
    // traduction des paroles, sur le téléphone
    implementation("com.google.mlkit:translate:17.0.3")
    implementation("com.google.mlkit:language-id:17.0.6")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.8.1")
    implementation("androidx.compose.material:material-icons-extended")

    // tests lancés avant chaque version
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    // captures d'écran sans téléphone
    testImplementation("org.robolectric:robolectric:4.13")
    testImplementation("androidx.test.ext:junit:1.2.1")
    testImplementation(platform("androidx.compose:compose-bom:2024.10.01"))
    testImplementation("androidx.compose.ui:ui-test-junit4")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.32.2")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.32.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}

// captures d'écran : Android simulé téléchargé par Gradle (fiable, en cache) au lieu de Robolectric (souvent en échec)
val robolectricJars: Configuration by configurations.creating
dependencies { robolectricJars("org.robolectric:android-all-instrumented:14-robolectric-10818077-i6") }
val copyRobolectric by tasks.registering(Copy::class) {
    from(robolectricJars)
    into(layout.buildDirectory.dir("robolectric"))
}

// captures d'écran : toujours enregistrées pendant les tests
tasks.withType<Test>().configureEach {
    if (project.hasProperty("shots")) {
        dependsOn(copyRobolectric)
        systemProperty("robolectric.offline", "true")
        systemProperty("robolectric.dependency.dir", layout.buildDirectory.dir("robolectric").get().asFile.absolutePath)
    }
    systemProperty("roborazzi.test.record", "true")
    testLogging { exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL; events("failed") }
    // les captures ne bloquent jamais une version : elles tournent à part (-Pshots)
    if (!project.hasProperty("shots")) exclude("**/ShotTest*") else filter { includeTestsMatching("*ShotTest*") }
}
