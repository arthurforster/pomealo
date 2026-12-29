# Privacy policy of Pomealo

*[Deutsche Fassung](PRIVACY.de.md) · Last changed: December 29, 2026*

Pomealo (“Pomealo for Mealie”, `app.pomealo`) is a free, open-source Android app by Arthur Forster. It is an unofficial client for [Mealie](https://mealie.io), a recipe manager people run on a server of their own.

**In short:** Pomealo talks to the Mealie server you enter and to nobody else. The developer receives no data, has no server for the app and cannot see your recipes, your account or your server address. There are no ads, no analytics, no crash reports and no trackers.

## What the app sends, and where

Everything goes to **the Mealie server whose address you enter**. Whoever runs that server, often you yourself, is responsible for the data on it. Depending on what you do, this is sent:

- **Signing in or creating an account:** name, username, email address and password.
- **Using the app:** recipes, meal plans, shopping lists, comments, ratings and settings.
- **Adding photos and files:** only the photos and documents you pick or take yourself.

The connection is encrypted (HTTPS) whenever your server offers it. If your server can only be reached over plain HTTP, as is common in home networks, the connection is not encrypted.

**Reading recipes with AI** is a feature of your Mealie server. The app hands the photo, link, text or document to your server. If the server uses an AI provider such as OpenAI, it passes the content on there. Which provider that is, is decided by whoever runs the server.

**Pictures from other websites:** if a recipe contains the web address of a picture, the app loads it from that website, which then sees your IP address, as with any visit in a browser.

**Links** such as this policy or “Support Pomealo” open in your browser, and only when you tap them. Ko-fi and GitHub have privacy policies of their own.

## What stays on your phone

- The server address and an access key, so you stay signed in. The key is encrypted with the Android Keystore. Your password is not stored.
- Running timers, the chosen look and a cache of pictures.

All of it is excluded from Android’s backups. Uninstalling the app removes it from the phone. Signing out removes the access key.

## Permissions

| Permission | What for |
|---|---|
| Internet, network state | Reaching your Mealie server. |
| Nearby devices / local network (from Android 17) | Reaching a Mealie server in your home network. The app does not search for other devices. |
| Notifications | Showing running and finished cooking timers. |
| Alarms and reminders | Letting timers ring to the second. |
| Vibration | When a timer has finished and for a few gestures. |

The app takes photos through your phone’s camera app and needs no access to the camera or your gallery.

## Deleting your account

Accounts you create in Pomealo are accounts **on your Mealie server**. The developer of Pomealo has no access to them. Only an admin of that server can delete an account, because Mealie does not let people do it themselves.

1. In Pomealo, open **More → your profile → Delete account** and tap **Send request**. This gives you a ready-made message for the admin of your server.
2. The admin deletes the account in Pomealo under **More → Administration → Users**, or on Mealie’s web page under the user settings.

You don’t need the app for this: simply ask the admin of your server.

**What gets deleted:** the profile with name, email address and photo, sign-in keys, shopping lists, meal plan entries and comments of this person. **What remains:** recipes pass to someone else in the group. If you want them gone as well, delete them first. Backups the server has already made remain until its admin removes them.

To delete only what is on your phone, sign out and uninstall the app.

## Children

The app is not aimed at children.

## Changes

If the app starts to handle data differently, this page changes with it. All earlier versions can be found in the [history on GitHub](https://github.com/arthurforster/pomealo/commits/main/PRIVACY.md).

## Contact

Arthur Forster, by the email address given on Pomealo’s Google Play page or through the [issues on GitHub](https://github.com/arthurforster/pomealo/issues). Issues are public, so please don’t post anything private there.
