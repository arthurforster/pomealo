# Pomealo for Mealie

**English** · [Deutsch](README.de.md)

An unofficial Android app for [Mealie](https://mealie.io), built with Kotlin and Jetpack Compose. Runs on Android 8 or newer and works with Mealie 3.0 or newer. Developed against Mealie 3.33.

The app speaks 22 languages: Arabic, Chinese (simplified and traditional), Czech, Danish, Dutch, English, French, German, Hindi, Indonesian, Italian, Japanese, Korean, Norwegian, Polish, Portuguese, Russian, Spanish, Swedish, Turkish and Ukrainian. Most of them were translated by AI and checked in context, so corrections by native speakers are very welcome.

## What it does

- **Recipes**: search, filters, favourites, ratings, comments, scaling servings, editing
- **Recipes read by AI**: hand over text, a photo, a document, a link or a video. Mealie extracts ingredients and steps and creates the recipe while you watch the progress. You set up the provider in the app; the key is stored on your Mealie server only.
- **Cooking mode**: step by step, with timers that ring even when the app is closed
- **Meal planner**: plan the week by drag and drop, or roll the dice
- **Shopping**: lists, categories, free text input, add whole recipes or weeks
- **Cook what you have**: suggestions based on the ingredients at home

## Staying signed in

When you sign in, the app creates its own API token for the device on your server and renews it before it expires. You are only signed out if you do so yourself, delete the token in Mealie, or the server regenerates its secret.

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

How everything moves and why, with all values: [ANIMATIONS.md](ANIMATIONS.md). What changed in each version: [CHANGELOG.md](CHANGELOG.md). Want to help? See [CONTRIBUTING.md](CONTRIBUTING.md).

## Keeping up with new Mealie versions

A small script compares the calls this app makes with the API of a Mealie server. It needs Python and nothing else:

```bash
python3 tools/check_api.py https://my-mealie.example
```

It lists what could break the app, what else changed and what is new. If all is well, `--save 3.34.0` stores that state as the new reference in `tools/mealie-api.json`.

Features that arrived after Mealie 3.0 are listed in [`ServerVersion.kt`](app/src/main/kotlin/app/mealie/client/data/ServerVersion.kt) and only show up if your server supports them.

## Support

Pomealo is free and nothing is locked. If you enjoy it, you can [buy Arthur a coffee](https://ko-fi.com/arthurforster).

## Authors and licence

Developed by **Arthur Forster** ([@arthurforster](https://github.com/arthurforster)) and **Claude**.

© 2026 Arthur Forster. Released under the [GNU General Public License v3.0](LICENSE): you may use, share and change the app. If you publish a modified version, its source code must be open as well.

Pomealo is an independent project and not affiliated with the Mealie team. Icons: [Lucide](https://lucide.dev), see [LIZENZEN.md](LIZENZEN.md).
