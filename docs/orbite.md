# Hush + Orbite

## Hush → Orbite
Broadcast `com.theo.hush.NOW_PLAYING` envoyé au paquet `com.theo.orbite` à chaque changement :
- `title`, `artist`, `album` : String
- `playing` : Boolean
- `positionMs`, `durationMs` : Long ; `at` : Long (SystemClock.elapsedRealtime au moment de l'envoi)
- `artUri` : String (content:// lisible par Orbite, pochette 256×256 PNG)

Côté Orbite (manifest) :
```xml
<receiver android:name=".HushReceiver" android:exported="true">
    <intent-filter><action android:name="com.theo.hush.NOW_PLAYING" /></intent-filter>
</receiver>
```

## Orbite → Hush
```kotlin
context.sendBroadcast(Intent("com.theo.hush.COMMAND").setPackage("com.theo.remote").putExtra("cmd", "next"))
```
`cmd` : `play`, `pause`, `toggle`, `next`, `prev`, `like`. Hush ignore un second `next` à moins de 1,5 s.
Orbite doit déclarer `<queries><package android:name="com.theo.remote" /></queries>`.
