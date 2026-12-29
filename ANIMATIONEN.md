# Animationsregeln

So bewegt sich Pomealo. Diese Datei ist die Vorlage für andere Projekte: erst die Regeln, dann alle Werte, dann die Bausteine mit Quelldatei.
Pfade ohne weitere Angabe liegen unter `app/src/main/kotlin/app/mealie/client/ui/`.

Vorbilder: ColorOS 17 (Milchglas, Überschwingen an Listenkanten, dunkler Rand oben) und Family (Fenster wachsen aus dem Knopf, der sie öffnet).

## 1. Die Grundregeln

1. **Alles ist eine Feder.** Feste Dauer nur, wo nichts am Finger hängt: Kreisblende, Konfetti, Dauerschleifen.
2. **Jederzeit unterbrechbar.** Greift der Finger ein, übernimmt er genau an der sichtbaren Stelle. Neue Bewegungen übernehmen Ort *und* Tempo der alten. Nichts springt, nichts sperrt Eingaben.
3. **Am Finger 1:1, danach Feder.** Solange der Finger zieht, folgt der Wert sofort, ohne Animation. Erst beim Loslassen übernimmt die Feder mit dem Tempo des Fingers.
4. **Alles kommt irgendwoher und geht dorthin zurück.** Ein Rezept wächst aus seiner Karte, ein Fenster aus seinem Knopf. Ausnahme: Was man wegwischt, fliegt in Wischrichtung weiter und kehrt nicht zum Knopf zurück.
5. **Verwandeln statt austauschen.** Gleiche Buchstaben gleiten an ihren neuen Platz, Ziffern rollen, Flächen verformen sich.
6. **Überschwingen ist Belohnung, nicht Standard.** Sichtbar nachfedern darf nur, was klein ist oder gefeiert wird. Große Flächen, Deckkraft, Farben und Fortschrittsleisten schwingen nie über.
7. **Sanft vor auffällig.** Schein, Unschärfe und Schatten so schwach, dass man sie erst vermisst, wenn sie fehlen. Im Zweifel weniger.
8. **Kein Zwischenzustand.** Zahlen und Titel ändern sich erst, wenn das neue Ergebnis da ist. Kein kurzes „Suche …“ zwischen zwei Trefferzahlen.
9. **Eine Berührung, eine Reaktion.** Nie zwei Effekte übereinander, vor allem nicht die Standardwelle von Android zusätzlich zum eigenen Effekt.
10. **Nur zeichnen, nicht neu aufbauen.** Pro Bild ändern sich nur Verschiebung, Größe, Drehung, Deckkraft und Zuschnitt.

## 2. Die Federn

Quelle: `motion/Springs.kt`. Masse ist immer 1. Dämpfung = 2 · Dämpfungsgrad · √Steifigkeit.

| Name | Dämpfungsgrad | Steifigkeit | Dämpfung | Wofür |
|---|---|---|---|---|
| `snappy` | 0,80 | 900 | 48,0 | direkte Antwort auf den Finger |
| `smooth` | 0,86 | 380 | 33,5 | Standard für Ort und Größe |
| `bouncy` | 0,52 | 420 | 21,3 | Belohnung, Zurückfedern von Tasten |
| `calm` | 1,00 | 260 | 32,2 | große Flächen |
| `fade` | 1,00 | 700 | 52,9 | Deckkraft und Farbe |
| `size` | 0,88 | 420 | 36,1 | Größenwechsel von Behältern |
| `shared` | 0,84 | 340 | 31,0 | Karte wird zur Seite |
| Listenkante | 1,00 | 210 | 29,0 | Rückweg nach dem Überziehen |

Übertragen auf andere Umgebungen:

- **Compose:** `spring(Dämpfungsgrad, Steifigkeit)`
- **Motion / Framer Motion:** `{ type: "spring", stiffness: 380, damping: 33.5, mass: 1 }`
- **SwiftUI:** `.spring(response: 2π/√Steifigkeit, dampingFraction: Dämpfungsgrad)`. Das ergibt für `snappy` 0,21 s, `smooth` 0,32 s, `bouncy` 0,31 s, `calm` 0,39 s, `fade` 0,24 s, Listenkante 0,43 s.
- **CSS:** nur für Bewegungen, die nie unterbrochen werden. Sonst eine Bibliothek mit echten Federn verwenden.

## 3. Die Bausteine

### Tippen · `motion/Press.kt`
- Größe sinkt beim Drücken: Standard 0,955, runde Knöpfe 0,88 bis 0,90, Listenzeilen 0,975 bis 0,985. Je größer die Fläche, desto weniger.
- Hinein mit `snappy`, zurück mit `bouncy`. Auch ein ganz kurzer Tipp taucht erst sichtbar ein.
- Unter dem Finger glimmt ein weicher Schein und folgt ihm (15 % hell, 17 % dunkel). Die Fläche lehnt sich höchstens 2 bis 5 dp in seine Richtung.
- Die Standardwelle des Systems ist überall aus. In der Leiste unten ist auch der Schein aus, dort antwortet die Markierung.

### Listenkanten · `motion/Overshoot.kt`
- Ziehen über den Rand: Der Inhalt folgt mit 52 % und gibt immer weniger nach, weiche Grenze bei 36 % der Fläche. Formel: `Weg · 0,52 · (1 − t)²`, `t = Auslenkung / (0,36 · Höhe)`.
- Schwung über den Rand: genau ein Überschwinger, höchstens 22 % der Fläche, kein Nachzittern.
- Zurückziehen entspannt erst das Gummi, dann bewegt sich die Liste.
- Gilt für jede scrollbare Fläche gleich.

### Karte wird Rezept · `Locals.kt`, `screens/DishScreen.kt`
- Foto und Seite sind *ein* Element, das aus der Karte wächst (`shared`). Die Seite darunter steht still und wird nicht eingefärbt.
- Unterwegs ist nur das fliegende Foto sichtbar. Das Foto der Karte bleibt aus und ist kurz vor der Landung (letzte 2 %) wieder da. So gibt es weder Lücke noch Blitzen noch Größensprung.
- Tasten, Verlauf und Ecken hängen am selben Fortschritt wie der Flug. Sie blenden weich mit und verschwinden nie auf einen Schlag.
- Das Foto scrollt langsamer als der Text (42 % des Wegs).

### Herunterziehen schließt die Seite · `motion/Stretch.kt`
- Beginnt der Finger ganz oben, zieht er die Seite zu, und die Zurück-Animation läuft im selben Maß mit.
- Schließen ab 24 % der Fotohöhe oder bei Schwung über 1800 px/s, sonst zurückfedern. Beim Überschreiten der Schwelle ein kurzes Vibrieren.
- Kommt die Liste erst mit Schwung oben an, dehnt sich nur das Foto. Niemals eine leere Fläche zeigen.

### Fenster · `components/Tray.kt`
- Wächst aus dem Knopf, der es öffnet, mit dessen Farbe, und wird dabei zu Glas. Die Eckenrundung geht von rund auf 30 dp.
- Auf mit `smooth`, zu mit `snappy`. Der Inhalt blendet erst ab 35 % des Wegs ein und wächst von 94 auf 100 %.
- Nach unten folgt es dem Finger 1:1. Losgelassen ab 28 % der Höhe oder 1400 px/s gleitet es unten hinaus, mit dem Schwung des Fingers.
- Nach oben gibt es wie Gummi nach, höchstens 64 dp, und kehrt ohne Restschwung zurück.
- Der Hintergrund dunkelt auf 34 % ab und wird beim Ziehen im gleichen Maß heller.

### Leiste unten · `Dock.kt`, `DockIcons.kt`
- Eine ruhige graue Fläche markiert den Bereich, ohne Schein. Beim Wechsel eilt die vordere Kante voraus (`snappy`), die hintere zieht nach (`smooth`). Dadurch dehnt sie sich kurz.
- Man kann mit dem Finger darüber gleiten: vordere Kante 0,9 / 2400, hintere 0,9 / 1000 (Dämpfungsgrad / Steifigkeit). Darüber schwebt der Name, je Feld ein feines Ticken, beim Loslassen öffnet sich der Bereich.
- Umriss und gefülltes Symbol sind **dieselbe Zeichnung**. Beim Aktivieren füllt sie sich, Innenlinien werden zu Aussparungen.
- Jedes Symbol bekommt einen kleinen Schubs in seiner Art: Das Buch klappt, die Kalenderringe hüpfen, der Korb federt in die Knie, die Person nickt. Feder 0,38 / 260, Ausschlag nur 5 bis 15 %.

### Text und Zahlen · `motion/MorphText.kt`
- Gemeinsame Buchstaben gleiten, neue steigen ein, alte steigen aus, je Zeichen etwas versetzt wie eine Welle.
- Ziffern rollen: aufwärts, wenn die Zahl wächst, sonst abwärts.

### Listen · `motion/Reveal.kt`, `motion/Collapse.kt`
- Erster Auftritt: 36 dp Anstieg, von 94 auf 100 %, je Element 38 ms später, höchstens 14 Elemente. Beim Zurückscrollen nie wiederholen.
- Entfernen: Der Eintrag fällt in sich zusammen (Höhe auf 0, Größe auf 55 %, ausblenden), nicht zur Seite. Die Nachbarn rücken gleichzeitig nach.
- Wischen zum Löschen: Die Zeile fliegt in Wischrichtung hinaus, dann schließt sich die Lücke. Jede Geste endet immer, keine Zeile bleibt hängen.
- Änderungen erscheinen sofort, der Server wird im Hintergrund gefragt.

### Aktualisieren · `motion/Pull.kt`
- Der Kreis folgt dem Finger und ist nach 132 dp voll. **In diesem Moment** wird geladen, noch unter dem Finger, mit einem kurzen Vibrieren. Je Zug genau einmal.
- Die Anzeige bleibt mindestens 650 ms stehen, damit nichts flackert.

### Hell und dunkel · `Root.kt`
- Kreisblende aus dem berührten Punkt, 460 ms, langsam beginnend und auslaufend. Jeder Tipp zählt, auch mitten in der Blende.

### Oberer und unterer Rand · `components/Pinned.kt`
- Oben: Unschärfe höchstens 5,6 dp, nach unten auslaufend, dazu ein dunkler Verlauf von 53 auf 0 %. Titel und Uhr werden dabei weiß. An der Fotos-App von ColorOS 17 ausgemessen.
- Erst sichtbar, wenn wirklich gescrollt wurde (ab 14 dp), weich eingeblendet mit `calm`.
- Unten: nur ein heller Schleier bis 52 %, keine Unschärfe.

### Glas, Schein und Schatten · `theme/Surfaces.kt`
- Milchglas: Unschärfe 24 dp, Deckkraft 60 bis 68 %, in der Leiste unten 80 bis 86 % für gute Lesbarkeit. Feine Lichtkante, **keine Verzerrung** des Hintergrunds.
- Farbige Knöpfe: farbiger Schatten 15 %, innen höchstens 9 % heller.
- Ecken mit stetiger Krümmung statt Viertelkreis.

### Besondere Momente · `motion/Blob.kt`, `motion/Particles.kt`, `motion/Liquid.kt`
- KI arbeitet: atmende Lichtkugel aus überlagerten Wellen, die sich nie sichtbar wiederholt.
- Favorit: kleiner Funkenring. Fertig gekocht: Konfetti.
- Timer: Flüssigkeit im Topf, die der Neigung des Handys folgt und nachschwappt.
- Anmeldung: Obst und Gemüse schwebt und kullert beim Schrittwechsel an neue Plätze.

### Schwebendes Obst · `ui/art/FloatingFruit.kt`, `ui/art/FruitPhysics.kt`
- **Ruhe:** Zwei langsame Schwingungen mit krummem Verhältnis je Richtung, 12 dp weit. So wiederholt sich nie etwas sichtbar. Dazu atmet jede Frucht um 1,2 % und etwa alle vier Sekunden wackelt eine kurz.
- **Greifen:** Die Frucht folgt dem Finger an einer straffen Feder (Steifigkeit 620, Dämpfung 0,8), legt sich in die Kurve und schiebt andere weg. Losgelassen schwingt sie an einer weichen Feder zurück (52, 0,36) und nimmt den Schwung mit.
- **Antippen:** zusammendrücken, vom Finger weghüpfen, elf Tropfen in der Farbe der Frucht. Runde Früchte rollen einmal herum.
- Die Rechnung läuft in festen Schritten von höchstens 1/240 Sekunde und kennt keine Oberfläche. Darum bleibt sie bei jeder Bildrate gleich und lässt sich testen.

## 4. Vibration
Sparsam, immer genau im Moment der Wirkung: Tippen leicht, Ticken beim Gleiten über Felder, etwas kräftiger beim Überschreiten einer Schwelle, lang nur beim langen Drücken.

## 5. Damit es weich läuft
- Bewegte Werte erst beim Zeichnen lesen (`graphicsLayer`, `drawBehind`), nie im Aufbau der Oberfläche. Im Web entspricht das `transform` und `opacity`.
- Zieh-Werte direkt setzen, nicht über eine nachlaufende Aufgabe. Sonst bricht eine verspätete Bewegung die Feder nach dem Loslassen ab. Siehe `motion/Slide.kt`.
- Pfade, Pinsel und Listen wiederverwenden, pro Bild nichts neu anlegen.
- Die höchste Bildrate des Geräts ausdrücklich anfordern (120 Hz).
- Dauerschleifen anhalten, sobald nichts mehr zu sehen ist oder sich alles beruhigt hat.

## 6. Prüfliste
- [ ] Mitten in der Bewegung anfassen: Folgt es ohne Sprung?
- [ ] Langsam ziehen, schnell werfen, umkehren, antippen: Endet jede Geste sauber?
- [ ] Zehnmal schnell tippen: Zählt jeder Tipp genau einmal?
- [ ] Erstes und letztes Bild einzeln ansehen: Blitzt, springt oder überlappt etwas?
- [ ] Hell und dunkel, mit und ohne Foto, erster und letzter Eintrag?
- [ ] Würde es weniger stark besser wirken?
