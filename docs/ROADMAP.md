# Scribery & Crafts – Roadmap

Stand: 19.11.2026, Branch `main`. Design: `Scribery_and_Crafts_Game_Design_Document.md`, Stationen `docs/STATIONS.md`, Fundorte `docs/DESIGN-FINDS.md` und `docs/DESIGN-STRUCTURES.md`, Händler `docs/DESIGN-VILLAGER.md`, Bücher `docs/BOOK-FORMAT.md`, Quellen `docs/CREDITS.md`.

## Fertig (Version 1.0)

- **Stationen:** Scribe's Lectern, Printing Press, Letter Cabinet, Translator's Desk, Minting Table (Ofen mit Brennstoff), Manuscript Archive, Bookshelf (Block, noch ohne Funktion).
- **Texte:** das ganze Johannesevangelium als 1.540 Manuskripte (Griechisch, Umschrift, Englisch), Archiv-Ansicht, Fundbiome thematisch.
- **Bücher:** Alphabet Primer, Grammar Book, Lexikon A–C, D–F, Thematic, Forms & Grammar, Complete Greek Lexicon.
- **Ostraka:** 30 echte Philogelos-Witze auf Griechisch, übersetzbar am Pult und am Tisch.
- **Scribe Villager:** eigener Beruf, fünf Handelsstufen, Fundbeutel, Fundkarte, Dubletten über das Archiv. Schreiberhaus in Ebene-, Taiga- und Schnee-Dörfern.
- **Fundorte:** Katakomben (nur unter der Erde), Wracks (Meer, andere Gewässer, geflutete Höhlen; folgen dem Gelände), Gräber, Karawane, Wanderer, eingestürzte Häuser in Sand und Schlamm (folgen dem Gelände), Suspicious Sand / Mud / Ice, Amphoren, Scherbenhaufen.
- **Daten und Tests:** Skripte unter `tools/`, Tests in `core/` (Daten, Ostraka, Gelände-Anpassung), Selbsttest für Oberflächen, Worldgen-Test auf dem Server.

## Vor oder kurz nach 1.0

- Im Spiel durchtesten: Schreiberhaus, Händlerpreise, Fundraten, Wracks und Häuser am Hang, Minting Table, Lampe.
- Preise und Fundraten balancieren (bisher geschätzt).
- Glossen der Ostraka prüfen (Entwurf).

## Entscheidungen vom 25.11.2026

- **Fundregister für lose Fragmente (zusätzlich zum Archiv-Schutz aus `docs/DESIGN-FINDS.md`):** Der Archiv-Schutz kennt nur, was schon im Archiv steht. Das Register soll zusätzlich verhindern, dass man ein Fragment in einer Truhe parkt und es neu würfeln lässt, und dass man eins verliert, weil man es kurz abgelegt hat.
  - **Pro Spieler.** Eintrag, sobald das Fragment **wirklich im Inventar des Spielers liegt** (aufgenommen, aus einer Truhe genommen, getauscht, im Inventar bewegt), nicht beim Erzeugen des Loots. Erkennen über das Fragment-Item selbst (`Item.inventoryTick`, nur Server, nur alle paar Sekunden); dort wird auch das Verfallsdatum verlängert.
  - **Verfallsdatum in Spieltagen.** Einmal pro Spieltag und beim Laden der Welt werden abgelaufene Einträge gelöscht. Solange ein Manuskript im Register steht, wird es für diesen Spieler nicht noch einmal erzeugt. Liegt ein Fragment auf einem Pult, wird der Eintrag bei jedem Öffnen verlängert.
  - **Doppelte nach Ablauf sind erlaubt.** Die meisten Fragmente kommen ohnehin aus Behältern und Blöcken (Amphoren, Sand, Schlamm), nicht frei in der Welt.
  - Lücke: Loot ohne beteiligten Spieler (Dispenser, Trichter) kennt keinen Spieler zum Fragen und ist nicht geschützt. Anzahl der Tage noch zu balancieren.
- **Dörfer:** Der Schreiber ist nur auffindbar, wenn jede Dorfart ein passendes Haus hat. Beim Test gab es kein Plains-Dorf mit einem passenden Villager. Für **jede Dorfart** (Plains, Wüste, Savanne, Taiga, Schnee) kommt ein eigenes, schön gebautes **Schreibhaus** mit dem Pult als Arbeitsblock (das ist die Stufe V2 aus `docs/DESIGN-VILLAGER.md`). Zuerst **derselbe Villager-Skin** überall, eigene Skins je Biom später.
- **Einsteigerbuch (Tutorial-Buch):** Jeder Spieler bekommt es **beim ersten Beitritt** ins Inventar (einmal pro Spieler, über einen gespeicherten Marker). Es erklärt nur die Grundlagen: Wenn du ein Fragment findest, kannst du es übersetzen; Hilfe gibt es bei den Villagern im Dorf (der Schreiber), dafür brauchst du Smaragde. Danach: welche Stationen man braucht (Pult, Presse, Lettern-Schrank, Minting Table, Übersetzungstisch), wie man Lettern gießt, druckt und übersetzt. **Mit Bildern** (Rezepte, Stationen): dafür müssen die Bücher Bilder darstellen können (Markdown `![alt](pfad)`, verkleinert auf Seitenbreite, mit Unterschrift auf einer Seite). Rezeptbilder gibt es schon (`docs/images/recipes`, erzeugt vom Selbsttest aus den echten Rezeptdateien).
- **Dokumentation auf Englisch:** `README.md` und `docs/TUTORIAL.md` sind angelegt. Roadmap und Entwürfe bleiben deutsch. Bei neuen Rezepten `./gradlew runSelftest` laufen lassen und die Bilder neu zuschneiden (Schritt „recipes“ im Selbsttest).

## Danach (1.1 und später)

- **Umbau der Strukturen:** Bauwerke als NBT-Vorlagen statt als Java-Code, ein gemeinsames Platzier-Werkzeug (Wasser, Stützen, Chunk-Grenzen), `Debug…`-Klassen umbenennen, schnelle Worldgen-Tests.
- **Bookshelf:** Bücher lagern und ordnen, Nachschlagen aus der Arbeits-Oberfläche heraus (letzte Seite merken, Tastenkürzel).
- **Eigene Schrift** für φ und Akzente.
- **Suspicious Ashes** in der Welt platzieren.
- **Restaurierungsaufträge**, Erfolge, griechische Eingabe, ein Geschichtsbuch.
- **Übersetzungstisch direkt am Manuskript** (ohne Presse, schwerer, ohne Umschrift).
- **Fabric-Version:** erst den Spielinhalt in ein Modul ohne Loader-Code ziehen, dann portieren.
