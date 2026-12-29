# Pomealo for Mealie

[English](README.md) · **Deutsch**

Inoffizielle Android-App für [Mealie](https://mealie.io), gebaut mit Kotlin und Jetpack Compose. Läuft ab Android 8 und mit Mealie ab Version 3.0, entwickelt gegen Mealie 3.33.

Die App spricht 22 Sprachen, darunter Deutsch, Englisch, Französisch, Spanisch, Türkisch, Arabisch, Chinesisch und Japanisch. Die meisten Übersetzungen stammen von einer KI und wurden im Zusammenhang geprüft. Korrekturen von Muttersprachlern sind sehr willkommen.

## Was sie kann

- **Rezepte**: Suche, Filter, Favoriten, Bewertungen, Kommentare, Portionen umrechnen, Bearbeiten
- **Rezepte per KI einlesen**: Text, Foto, Dokument, Link oder Video hineingeben, Mealie liest Zutaten und Schritte aus und legt das Rezept an, mit Live-Fortschritt. Der Anbieter wird in der App eingerichtet, der Schlüssel liegt nur auf dem Mealie-Server.
- **Kochmodus**: Schritt für Schritt, mit Timern, die auch bei geschlossener App klingeln
- **Planer**: Woche per Ziehen und Ablegen planen, Gerichte auswürfeln
- **Einkauf**: Listen, Kategorien, Freitext-Eingabe, ganze Rezepte oder Wochen übernehmen
- **Kochen, was da ist**: Vorschläge aus vorhandenen Zutaten

## Angemeldet bleiben

Beim Anmelden legt die App auf dem Server ein eigenes API-Token für das Gerät an und erneuert es selbst, bevor es abläuft. Die Anmeldung endet nur, wenn du dich abmeldest, das Token in Mealie löschst oder der Server sein Geheimnis neu erzeugt.

## Bauen

Android SDK 37 und JDK 21 genügen, es gibt keine GitHub Actions:

```
./gradlew :app:assembleRelease
```

Die APK liegt danach in `app/build/outputs/apk/release/`. Der Signaturschlüssel gehört nach `signing/pomealo-release.jks`, Passwort und Alias nach `signing/signing.properties`. Beides ist nicht im Repo; fehlt etwas davon, wird mit dem Debug-Schlüssel signiert. Updates lassen sich nur über eine Installation mit demselben Schlüssel einspielen.

## Aufbau

| Ordner | Inhalt |
| --- | --- |
| `data` | Schnittstelle zu Mealie, Anmeldung, Zwischenspeicher, Importe, Timer |
| `ui/motion` | Federn, Tippen mit Lichtschein, Overshoot an Listenkanten, Textübergänge, Shader |
| `ui/theme` | Farben, Glas, weiche Ecken, Symbole |
| `ui/components`, `ui/screens` | Bausteine und Bildschirme |

Wie sich alles bewegt und warum, mit allen Werten: [ANIMATIONS.md](ANIMATIONS.md) (Englisch).

Was sich je Version geändert hat, steht im [Changelog](CHANGELOG.md).

## Mit neuen Mealie-Versionen Schritt halten

Ein kleines Skript vergleicht, was die App von Mealie benutzt, mit der Schnittstelle eines Servers. Es braucht nur Python und keine weiteren Pakete:

```bash
python3 tools/check_api.py https://mein-mealie.example
```

Es zeigt, was die App kaputt machen könnte, was sich sonst geändert hat und was neu ist. Passt alles, speichert `--save 3.34.0` diesen Stand als neuen Vergleich in `tools/mealie-api.json`.

Die App läuft mit Mealie ab Version 3.0. Funktionen, die es erst später gab, stehen in [`ServerVersion.kt`](app/src/main/kotlin/app/mealie/client/data/ServerVersion.kt) und erscheinen nur, wenn der Server sie kann.

## Unterstützen

Pomealo ist kostenlos, und nichts ist gesperrt. Wenn dir die App gefällt, kannst du [Arthur einen Kaffee ausgeben](https://ko-fi.com/arthurforster).

## Autoren und Lizenz

Entwickelt von **Arthur Forster** ([@arthurforster](https://github.com/arthurforster)) und **Claude**.

© 2026 Arthur Forster. Veröffentlicht unter der [GNU General Public License v3.0](LICENSE): Du darfst die App nutzen, weitergeben und verändern. Veröffentlichst du eine veränderte Fassung, muss ihr Quellcode ebenfalls offen sein.

Pomealo ist ein unabhängiges Projekt und gehört nicht zum Mealie-Team. Symbole: [Lucide](https://lucide.dev), siehe [LIZENZEN.md](LIZENZEN.md).
