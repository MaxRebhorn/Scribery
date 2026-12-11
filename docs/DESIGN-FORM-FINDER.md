# Design: Form Finder Potion

Status: gebaut in 1.1.0-beta.51 (ein Papyrus Scrap je Flasche, 3:00, keine Redstone-Verlängerung). Das Mockup zeigt den Entwurf.

![Mockup](images/design-form-finder.png)

## Idee
Wer den Trank trinkt, sieht 3 Minuten lang die Form eines Wortes, sobald der Zeiger darüber steht. **Was das Wort heißt, verrät er nicht:** keine Übersetzung, keine
Grundform. Man muss weiter selbst raten und kann zum Beispiel überlegen: "Im Lexikon steht ein Wort, das ähnlich klingt,
das hier ist vielleicht diese Form davon."

## Brauen
Braustand: **Wasserflasche + Papyrus Scrap** → **Form Finder Potion** (3:00).
Papyrus Scrap ist bisher nur Brennstoff und bekommt damit einen Zweck.

## Wirkung
- Eigener Statuseffekt "Form Sight" mit Anzeige und Restzeit wie bei Vanilla-Effekten.
- Tooltip über einem Wort, nur Grammatik: Wortart, Zeitform mit kurzer Erklärung, Genus verbi und Modus, Person und Zahl.
  Bei Nomen, Adjektiven und Artikeln: Fall, Zahl, Geschlecht.
- **Koop:** Hat eine Person am selben Tisch den Effekt, sehen alle dort die Tooltips.
- Wo: zuerst Übersetzertisch, Pult und Presse (griechische Vorlage). Archiv als zweiter Schritt.

## Technik
- Die Formcodes liegen schon in den Manuskripten (`morph`, z. B. `V-IAI-3S`, 537 verschiedene). Ein kleiner Decoder in `core`
  macht daraus die Zeilen, mit einem Test über alle Codes.
- Neue Daten braucht es nicht: Alles steht im Formcode.
- Effekt, Trank und Braurezept für NeoForge und Fabric; im Koop meldet der Client den Effekt im Cursor-Paket mit.

## Offene Fragen
1. Reicht ein Papyrus Scrap je Flasche, oder soll der Trank teurer sein?
2. Soll Redstone ihn wie bei Vanilla auf 8 Minuten verlängern?
3. Sollen die Erklärungen auf Englisch bleiben, wie der Rest des Mods?
