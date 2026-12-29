<div align="center">

<img src="docs/icon.png" width="112" alt="App-Symbol von Pomealo: eine dampfende Schale aus einer halben Pomelo">

# Pomealo for Mealie

**Eine schnelle, liebevoll animierte Android-App für deinen eigenen [Mealie](https://mealie.io)-Rezeptserver.**

![Android 8+](https://img.shields.io/badge/Android-8%2B-E2501C)
![Mealie 3.0+](https://img.shields.io/badge/Mealie-3.0%2B-E2501C)
![22 Sprachen](https://img.shields.io/badge/Sprachen-22-E2501C)
[![Lizenz: GPL-3.0](https://img.shields.io/badge/Lizenz-GPL--3.0-E2501C)](LICENSE)

[English](README.md) · **Deutsch** · [Datenschutz](PRIVACY.de.md)

<img src="docs/screenshots/home.webp" width="24%" alt="Startseite mit dem Gericht von heute und Kochbüchern">
<img src="docs/screenshots/recipe.webp" width="24%" alt="Rezept mit Foto, Zeiten und Bewertung">
<img src="docs/screenshots/plan.webp" width="24%" alt="Planer für die Woche">
<img src="docs/screenshots/shopping.webp" width="24%" alt="Einkaufsliste nach Kategorien">

</div>

Pomealo ist eine kostenlose, inoffizielle App für Mealie, gebaut mit Kotlin und Jetpack Compose. Kein eigenes Konto, keine Werbung, kein Tracking: Die App spricht nur mit deinem Server.

## Was sie kann

- 📖 **Rezepte**: suchen, filtern, bewerten, kommentieren, Portionen umrechnen und alles bearbeiten
- ✨ **Rezepte per KI einlesen**: Text, Foto, Dokument, Link oder Video hineingeben. Mealie liest Zutaten und Schritte aus, und du siehst dabei zu. Den Anbieter wählst du selbst, der Schlüssel liegt nur auf deinem Mealie-Server.
- 🍳 **Kochmodus**: Schritt für Schritt, mit Timern, die auch bei geschlossener App klingeln
- 📅 **Planer**: Gerichte von Tag zu Tag ziehen oder auswürfeln
- 🧺 **Einkauf**: mehrere Listen, nach Kategorien sortiert, mit freier Eingabe; ganze Rezepte oder Wochen übernehmen
- 🥕 **Kochen, was da ist**: Ideen aus den Zutaten, die du zu Hause hast
- 🛠️ **Mealie verwalten**: Kochbücher, Lebensmittel, Einheiten, Haushalte, Nutzer, Sicherungen und mehr, ganz ohne Browser
- 🔑 **Angemeldet bleiben**: Die App hat ein eigenes API-Token auf deinem Server und erneuert es selbst
- 🌍 **22 Sprachen**, auch von rechts nach links, hell und dunkel

<div align="center">

<img src="docs/screenshots/recipe-dark.webp" width="24%" alt="Rezept im Dunkelmodus">
<img src="docs/screenshots/cook-dark.webp" width="24%" alt="Kochmodus mit Timer">
<img src="docs/screenshots/create-dark.webp" width="24%" alt="Wege, ein Rezept anzulegen">
<img src="docs/screenshots/login.webp" width="24%" alt="Anmeldeseite mit Obst zum Herumwerfen">

</div>

## Loslegen

**[Neueste APK herunterladen](https://github.com/arthurforster/pomealo/releases/latest)**, auf dem Handy öffnen und die Installation erlauben. Neue Versionen installierst du einfach darüber und bleibst angemeldet.

Du brauchst ein Handy ab Android 8 und einen [Mealie-Server](https://docs.mealie.io) ab Version 3.0; entwickelt wird Pomealo gegen 3.33. Gib die Adresse deines Servers ein, mit oder ohne `https://`, und melde dich an.

Funktionen, die erst neuere Mealie-Versionen mitbringen, erscheinen nur, wenn dein Server sie kann.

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
| `ui/art` | gezeichnetes Obst und seine Physik |
| `ui/theme` | Farben, Glas, weiche Ecken, Symbole |
| `ui/components`, `ui/screens` | Bausteine und Bildschirme |

Texte und Bilder für Google Play liegen in `fastlane/metadata/android`, ein Ordner je Sprache.

Wie sich alles bewegt und warum, mit allen Werten: [ANIMATIONS.md](ANIMATIONS.md) (Englisch).

Was sich je Version geändert hat, steht im [Changelog](CHANGELOG.md).

## Mit neuen Mealie-Versionen Schritt halten

Ein kleines Skript vergleicht, was die App von Mealie benutzt, mit der Schnittstelle eines Servers. Es braucht nur Python und keine weiteren Pakete:

```bash
python3 tools/check_api.py https://mein-mealie.example
```

Es zeigt, was die App kaputt machen könnte, was sich sonst geändert hat und was neu ist. Passt alles, speichert `--save 3.34.0` diesen Stand als neuen Vergleich in `tools/mealie-api.json`.

Funktionen, die es in Mealie 3.0 noch nicht gab, stehen in [`ServerVersion.kt`](app/src/main/kotlin/app/mealie/client/data/ServerVersion.kt).

## Übersetzungen

Die App spricht Arabisch, Chinesisch (vereinfacht und traditionell), Dänisch, Deutsch, Englisch, Französisch, Hindi, Indonesisch, Italienisch, Japanisch, Koreanisch, Niederländisch, Norwegisch, Polnisch, Portugiesisch, Russisch, Schwedisch, Spanisch, Tschechisch, Türkisch und Ukrainisch. Das meiste hat eine KI übersetzt und im Zusammenhang geprüft. Korrekturen von Muttersprachlern sind sehr willkommen.

## Unterstützen

Pomealo ist kostenlos, und nichts ist gesperrt. Wenn dir die App gefällt, kannst du [Arthur einen Kaffee ausgeben](https://ko-fi.com/arthurforster).

## Autoren und Lizenz

Entwickelt von **Arthur Forster** ([@arthurforster](https://github.com/arthurforster)) und **Claude**.

© 2026 Arthur Forster. Veröffentlicht unter der [GNU General Public License v3.0](LICENSE): Du darfst die App nutzen, weitergeben und verändern. Veröffentlichst du eine veränderte Fassung, muss ihr Quellcode ebenfalls offen sein.

Pomealo ist ein unabhängiges Projekt und gehört nicht zum Mealie-Team. Rezeptfotos in den Screenshots: [Unsplash](https://unsplash.com/license). Symbole: [Lucide](https://lucide.dev), siehe [LIZENZEN.md](LIZENZEN.md).
