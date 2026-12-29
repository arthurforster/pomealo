# Wunschliste

Hier steht jeder Wunsch zur App, damit nichts verloren geht. Neues kommt unten unter „Offen“ dazu.
Stand: `[ ]` offen, `[~]` gebaut, noch nicht geprüft, `[x]` gebaut und mit der echten App geprüft. Drucken, Teilen an andere Apps und die Dateiauswahl gehen nur am Handy zu prüfen, das steht noch aus.

## Gilt immer
- Repo und App: Englisch ist die Hauptsprache, Deutsch die zweite
- Zu jeder Version gehört ein Eintrag im [Changelog](CHANGELOG.md), geschrieben für Nutzer
- Keine GitHub Actions ohne ausdrückliche Zustimmung, die APK wird lokal gebaut
- Autoren im Repo und in den Commits: immer Arthur Forster und Claude. In der App selbst steht nur Arthur Forster

## Version 1.0.3
- [x] Suche: „x Treffer“ springt beim Tippen nicht mehr
- [x] Rezept nach unten wischen: schließt ohne Sprung, ohne Weiß, ohne Überschneiden
- [x] Einkauf: Wegwischen bleibt nicht mehr hängen
- [x] Einkauf: Letztes Teil löschen, Titel springt nicht mehr hin und her
- [x] Einkauf: Kategorien umbenennen, färben, löschen
- [x] Einkaufskorb: Umriss und gefüllte Form sind gleich
- [x] Leiste unten: mit dem Finger darüber gleiten, Symbole bewegen sich sanft
- [x] Fenster nach unten gewischt: fliegt nicht mehr zu den drei Punkten zurück
- [x] Fenster nach oben ziehen: gibt überall weich nach und springt beim Loslassen nicht mehr hoch
- [x] Planer: Würfel fragt nach der Mahlzeit
- [x] Planer: Entferntes fällt in sich zusammen
- [x] Planer: Tag in der Leiste antippen lässt ihn aufleuchten, Datum klein neben jedem Tag
- [x] Planer: Knopf „Heute“ springt zurück in die aktuelle Woche
- [x] „Rezepte“ nochmal antippen öffnet die Suche mit Tastatur
- [x] Buttons leuchten sanfter
- [x] Leiste unten: keine Standard-Welle mehr beim Antippen
- [x] Herunterziehen aktualisiert, sobald der Kreis voll ist, nicht erst beim Loslassen

## Offen
- [x] App-Symbol flach, ohne Verläufe
- [x] Danke-Knopf unter „Mehr“ zu ko-fi.com/arthurforster, schaltet nichts frei; dazu der Sponsor-Knopf auf GitHub
- [x] Repo öffentlich stellen (umbenannt ist es, macht Arthur selbst). Auf main liegt 1.3.0
- [x] Aufräumrunde vor dem Veröffentlichen, sobald die Arbeit des Agenten übernommen ist:
  - [x] App auf Englisch (Hauptsprache) und Deutsch, mit Prüfprogramm und Begriffsliste für weitere Sprachen, auch für Schrift von rechts nach links
  - [x] Danach viele weitere Sprachen: Französisch, Spanisch, Italienisch, Portugiesisch (Brasilien), Niederländisch, Polnisch, Tschechisch, Schwedisch, Dänisch, Norwegisch, Russisch, Ukrainisch, Türkisch, Arabisch, Hindi, Indonesisch, Chinesisch (vereinfacht und traditionell), Japanisch, Koreanisch
  - [x] Jede Übersetzung unabhängig gegenlesen, mit Bildschirm und Zusammenhang, nicht nur Wort für Wort
  - [x] Einheitliche Formatierung, große Dateien teilen, Logik von der Oberfläche trennen
  - [x] Mehr automatische Tests, abgebrochene Ladevorgänge nicht als Fehler behandeln
  - [x] Kommentare, Animationsregeln und Werkzeuge auf Englisch
  - [x] README, Changelog und Anleitung zum Mitmachen auf Englisch, README zusätzlich auf Deutsch
- [x] Aktuell bleiben: Abgleich mit neuen Mealie-Versionen als Skript, Funktionen nur zeigen, wenn der Server sie kann
- [x] Anmeldebildschirm: Kern der Avocado sitzt mittig, Pomelo und Zitrone ohne Blatt
- [x] Anmeldebildschirm: Obst bewegt sich von allein, lässt sich schieben und werfen und reagiert aufs Antippen
- [x] Anmeldebildschirm: aufgeschnittene Pomelo groß statt der Tomate, Tomate statt der Aubergine
- [x] Name: Pomealo, im Store „Pomealo for Mealie“, Kennung app.pomealo
- [x] Symbol: dampfende Schale aus einer halben Pomelo, auf gemeinsamem Raster, geprüft in allen Formen, einfarbig und klein
- [x] Nie wieder die Weboberfläche: alles, was Mealie im Web kann, auch in der App
  - [x] Rezept bearbeiten: Nährwerte, Notizen, Küchengeräte, Ertrag, Original-Link, Abschnitte, Zutat mit Menge, Einheit und Lebensmittel, Zutaten mit Schritten verknüpfen, Anhänge, Einstellungen, Foto löschen oder per Link holen
  - [x] Rezept-Aktionen: „Gekocht“ mit Notiz und Foto, Verlauf, Freigabe-Links verwalten, Export und Import als Zip, Drucken und PDF, Import aus HTML/JSON und vielen Links
  - [x] Ordnung: Kochbücher, Kategorien, Tags, Küchengeräte, Lebensmittel, Einheiten verwalten, zusammenführen, aufräumen; mehrere Rezepte auf einmal ändern
  - [x] Planer und Einkauf: Regeln für den Würfel, Notizen, Wochenbeginn, Kalender-Link; Einkauf mit allen Feldern, Reihenfolge der Kategorien, Rezepte auf der Liste
  - [x] Profil und Haushalt: Name, E-Mail, Passwort, Foto, API-Schlüssel, Mitglieder, Rechte, Einladungen, Einstellungen
  - [x] Automatik und Umzug: Benachrichtigungen, Webhooks, Rezept-Aktionen, Daten aus anderen Apps, Grunddaten
  - [x] Verwaltung (nur Admins): Nutzer, Haushalte, Gruppen, Sicherungen, Wartung, Server-Prüfung, KI-Anweisungen
  - [x] Nachtrag: eigene Kommentare bearbeiten und löschen; eingerichteten KI-Anbieter bearbeiten und erneut testen
- [x] Leiste: Symbole gehen beim mehrfachen Drüberziehen kaputt; Tipp auf das markierte Symbol soll dessen Animation spielen
- [x] Textwechsel: ganzes Wort nach oben raus, neues von unten rein, Breite gleitet mit; Zahlen bleiben wie sie sind
- [x] Leere Seiten: Symbol nicht mehr animieren, wenn man die Seite öffnet
- [x] Planer: Gericht auf einen anderen Tag ziehen ließ die App hängen; es landet jetzt genau auf seinem Platz
- [~] Viel weniger Vibration: Tippen und Blättern sind still, spürbar bleiben nur wenige Momente
- [x] README mit Screenshots und Symbol, auf Englisch und Deutsch
- [~] Google Play: Texte in 22 Sprachen, Bilder, Datenschutzerklärung, „Konto löschen“, passende Berechtigungen und signiertes Paket; hochladen und Formulare macht Arthur in der Play Console
