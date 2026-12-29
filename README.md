<div align="center">

<img src="docs/icon.png" width="112" alt="Pomealo app icon: a steaming bowl made from half a pomelo">

# Pomealo for Mealie

**A fast, beautifully animated Android app for your own [Mealie](https://mealie.io) recipe server.**

![Android 8+](https://img.shields.io/badge/Android-8%2B-E2501C)
![Mealie 3.0+](https://img.shields.io/badge/Mealie-3.0%2B-E2501C)
![22 languages](https://img.shields.io/badge/languages-22-E2501C)
[![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-E2501C)](LICENSE)

**English** · [Deutsch](README.de.md) · [Privacy](PRIVACY.md)

<img src="docs/screenshots/home.webp" width="24%" alt="Home page with today's meal and cookbooks">
<img src="docs/screenshots/recipe.webp" width="24%" alt="Recipe with photo, times and rating">
<img src="docs/screenshots/plan.webp" width="24%" alt="Meal plan for the week">
<img src="docs/screenshots/shopping.webp" width="24%" alt="Shopping list sorted by category">

</div>

Pomealo is a free, unofficial companion for Mealie, built with Kotlin and Jetpack Compose. There is no account to create, no ads and no tracking: the app talks to your server and to nobody else.

## What it does

- 📖 **Recipes**: search, filter, rate, comment, scale servings and edit everything
- ✨ **Recipes read by AI**: hand over text, a photo, a document, a link or a video. Mealie extracts ingredients and steps while you watch the progress. You choose the provider; the key is stored on your Mealie server only.
- 🍳 **Cooking mode**: step by step, with timers that ring even when the app is closed
- 📅 **Meal plan**: drag meals from day to day, or roll the dice
- 🧺 **Shopping**: several lists, sorted by category, with free text input; add whole recipes or weeks
- 🥕 **Cook what you have**: ideas based on the ingredients at home
- 🛠️ **Manage Mealie**: cookbooks, foods, units, households, users, backups and more, without opening the browser
- 🔑 **Stay signed in**: the app has its own API token on your server and renews it by itself
- 🌍 **22 languages**, including right to left, in light and dark

<div align="center">

<img src="docs/screenshots/recipe-dark.webp" width="24%" alt="Recipe in dark mode">
<img src="docs/screenshots/cook-dark.webp" width="24%" alt="Cooking mode with a timer">
<img src="docs/screenshots/create-dark.webp" width="24%" alt="Ways to add a recipe">
<img src="docs/screenshots/login.webp" width="24%" alt="Sign-in page with fruit you can throw around">

</div>

## Getting started

**[Download the latest APK](https://github.com/arthurforster/pomealo/releases/latest)**, open it on your phone and allow the installation. Later versions install right over it, and you stay signed in.

You need a phone with Android 8 or newer and a [Mealie server](https://docs.mealie.io) running version 3.0 or newer; Pomealo is developed against 3.33. Enter the address of your server, with or without `https://`, and sign in.

Features that newer Mealie versions added only show up if your server supports them.

## Building

You need Android SDK 37 and JDK 21. There are no GitHub Actions:

```bash
./gradlew :app:assembleRelease
```

The APK ends up in `app/build/outputs/apk/release/`. Put your signing key in `signing/pomealo-release.jks`, and its password and alias in `signing/signing.properties`. Neither is part of this repository; without them the build is signed with the debug key. Updates only install over a version signed with the same key.

## Structure

| Folder | Contents |
| --- | --- |
| `data` | Mealie API, session, cache, imports, timers |
| `ui/motion` | springs, press feedback, overscroll, text transitions, shaders |
| `ui/art` | drawn fruit and its physics |
| `ui/theme` | colours, glass, soft corners, icons |
| `ui/components`, `ui/screens` | building blocks and screens |

Texts and pictures for Google Play are in `fastlane/metadata/android`, one folder per language.

How everything moves and why, with all values: [ANIMATIONS.md](ANIMATIONS.md). What changed in each version: [CHANGELOG.md](CHANGELOG.md). Want to help? See [CONTRIBUTING.md](CONTRIBUTING.md).

## Keeping up with new Mealie versions

A small script compares the calls this app makes with the API of a Mealie server. It needs Python and nothing else:

```bash
python3 tools/check_api.py https://my-mealie.example
```

It lists what could break the app, what else changed and what is new. If all is well, `--save 3.34.0` stores that state as the new reference in `tools/mealie-api.json`.

Features that arrived after Mealie 3.0 are listed in [`ServerVersion.kt`](app/src/main/kotlin/app/mealie/client/data/ServerVersion.kt).

## Translations

The app speaks Arabic, Chinese (simplified and traditional), Czech, Danish, Dutch, English, French, German, Hindi, Indonesian, Italian, Japanese, Korean, Norwegian, Polish, Portuguese, Russian, Spanish, Swedish, Turkish and Ukrainian. Most of it was translated by AI and checked in context, so corrections by native speakers are very welcome.

## Support

Pomealo is free and nothing is locked. If you enjoy it, you can [buy Arthur a coffee](https://ko-fi.com/arthurforster).

## Authors and licence

Developed by **Arthur Forster** ([@arthurforster](https://github.com/arthurforster)) and **Claude**.

© 2026 Arthur Forster. Released under the [GNU General Public License v3.0](LICENSE): you may use, share and change the app. If you publish a modified version, its source code must be open as well.

Pomealo is an independent project and not affiliated with the Mealie team. Recipe photos in the screenshots: [Unsplash](https://unsplash.com/license). Icons: [Lucide](https://lucide.dev), see [LIZENZEN.md](LIZENZEN.md).
