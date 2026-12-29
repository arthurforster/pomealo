# Datenschutzerklärung von Pomealo

*[English version](PRIVACY.md) · Zuletzt geändert: 29. Dezember 2026*

Pomealo („Pomealo for Mealie“, `app.pomealo`) ist eine kostenlose, quelloffene Android-App von Arthur Forster. Sie ist eine inoffizielle App für [Mealie](https://mealie.io), eine Rezeptverwaltung, die man auf einem eigenen Server betreibt.

**Kurz gesagt:** Pomealo spricht mit dem Mealie-Server, den du einträgst, und mit niemandem sonst. Der Entwickler bekommt keine Daten, betreibt keinen Server für die App und kann weder deine Rezepte noch dein Konto oder deine Serveradresse sehen. Es gibt keine Werbung, keine Nutzungsanalyse, keine Absturzberichte und keine Tracker.

## Was die App sendet, und wohin

Alles geht an **den Mealie-Server, dessen Adresse du einträgst**. Für die Daten dort ist verantwortlich, wer ihn betreibt, oft also du selbst. Je nachdem, was du tust, wird Folgendes gesendet:

- **Anmelden oder Konto anlegen:** Name, Benutzername, E-Mail-Adresse und Passwort.
- **App nutzen:** Rezepte, Essenspläne, Einkaufslisten, Kommentare, Bewertungen und Einstellungen.
- **Fotos und Dateien hinzufügen:** nur die Fotos und Dokumente, die du selbst auswählst oder aufnimmst.

Die Verbindung ist verschlüsselt (HTTPS), sobald dein Server das anbietet. Ist er nur über einfaches HTTP erreichbar, wie es im Heimnetz oft vorkommt, ist sie nicht verschlüsselt.

**Rezepte mit KI einlesen** ist eine Funktion deines Mealie-Servers. Die App gibt das Foto, den Link, den Text oder das Dokument an deinen Server. Nutzt er einen KI-Anbieter wie OpenAI, reicht er den Inhalt dorthin weiter. Welcher Anbieter das ist, bestimmt, wer den Server betreibt.

**Bilder von anderen Webseiten:** Enthält ein Rezept die Webadresse eines Bildes, lädt die App es von dieser Webseite. Die Seite sieht dabei deine IP-Adresse, wie bei jedem Besuch im Browser.

**Links** wie diese Erklärung oder „Pomealo unterstützen“ öffnen sich im Browser, und nur, wenn du sie antippst. Für Ko-fi und GitHub gelten deren eigene Datenschutzerklärungen.

## Was auf deinem Handy bleibt

- Die Serveradresse und ein Zugangsschlüssel, damit du angemeldet bleibst. Der Schlüssel ist mit dem Android Keystore verschlüsselt. Dein Passwort wird nicht gespeichert.
- Laufende Timer, die gewählte Darstellung und ein Zwischenspeicher für Bilder.

All das ist von Androids Sicherungen ausgenommen. Wenn du die App deinstallierst, verschwindet es vom Handy. Beim Abmelden wird der Zugangsschlüssel gelöscht.

## Berechtigungen

| Berechtigung | Wofür |
|---|---|
| Internet, Netzwerkstatus | Deinen Mealie-Server erreichen. |
| Geräte in der Nähe / lokales Netzwerk (ab Android 17) | Einen Mealie-Server im Heimnetz erreichen. Die App sucht nicht nach anderen Geräten. |
| Benachrichtigungen | Laufende und abgelaufene Koch-Timer anzeigen. |
| Wecker und Erinnerungen | Timer auf die Sekunde genau klingeln lassen. |
| Vibration | Wenn ein Timer abgelaufen ist und bei wenigen Gesten. |

Fotos nimmt die App über die Kamera-App deines Handys auf. Sie braucht keinen Zugriff auf Kamera oder Galerie.

## Konto löschen

Konten, die du in Pomealo anlegst, sind Konten **auf deinem Mealie-Server**. Der Entwickler von Pomealo hat darauf keinen Zugriff. Nur ein Admin dieses Servers kann ein Konto löschen, denn Mealie erlaubt es den Nutzern nicht selbst.

1. Öffne in Pomealo **Mehr → dein Profil → Konto löschen** und tippe auf **Anfrage senden**. Du bekommst eine fertige Nachricht für den Admin deines Servers.
2. Der Admin löscht das Konto in Pomealo unter **Mehr → Verwaltung → Nutzer** oder auf der Webseite von Mealie in der Nutzerverwaltung.

Die App brauchst du dafür nicht: Frag einfach den Admin deines Servers.

**Was gelöscht wird:** das Profil mit Name, E-Mail-Adresse und Foto, Zugangsschlüssel, Einkaufslisten, Planeinträge und Kommentare dieser Person. **Was bleibt:** Rezepte gehen an jemand anderen in der Gruppe über. Sollen sie auch weg, lösche sie vorher. Sicherungen, die der Server schon angelegt hat, bleiben, bis sein Admin sie entfernt.

Um nur zu löschen, was auf deinem Handy liegt, melde dich ab und deinstalliere die App.

## Kinder

Die App richtet sich nicht an Kinder.

## Änderungen

Geht die App einmal anders mit Daten um, ändert sich auch diese Seite. Alle früheren Fassungen stehen im [Verlauf auf GitHub](https://github.com/arthurforster/pomealo/commits/main/PRIVACY.md).

## Kontakt

Arthur Forster, über die E-Mail-Adresse auf der Google-Play-Seite von Pomealo oder über die [Issues auf GitHub](https://github.com/arthurforster/pomealo/issues). Issues sind öffentlich, schreib dort also bitte nichts Privates hinein.
