<p align="center">
  <img src="docs/images/banner.png" alt="Scribery & Crafts" width="100%">
</p>

<p align="center">
  <a href="https://github.com/MaxRebhorn/Scribery/releases"><img src="https://img.shields.io/github/v/release/MaxRebhorn/Scribery?include_prereleases&label=release&color=9c2f25" alt="Latest release"></a>
  <img src="https://img.shields.io/badge/Minecraft-1.21.1-7a5230" alt="Minecraft 1.21.1">
  <img src="https://img.shields.io/badge/NeoForge-21.1-5a3a22" alt="NeoForge 21.1">
  <img src="https://img.shields.io/badge/Fabric-0.16%2B-5a3a22" alt="Fabric">
  <img src="https://img.shields.io/badge/Java-21-4a4d54" alt="Java 21">
</p>

A Minecraft mod for people who **want to learn biblical Greek**. We all know it: Greek is a genuinely annoying language to learn. New letters, endings everywhere, and textbooks that start with a page of grammar tables. Scribery & Crafts is a small starter for it, inside a game you already play.

It is built on the **Gospel of John**, because compared to the rest of the New Testament John writes in fairly simple Greek: short sentences, a small vocabulary and the same words again and again (*light*, *life*, *word*, *to believe*). You dig up torn manuscripts of the Gospel, set their words in Latin transliteration with metal letter types on a printing press, translate it word by word at a desk, and slowly fill an archive with your own copy of the whole Gospel.

**[⬇ Download the beta](https://github.com/MaxRebhorn/Scribery/releases)** · for NeoForge and Fabric

> **Beta.** The whole game loop is in and playable, but it has not been played much by real players yet. Prices, find rates, difficulty and the Greek glosses will change with your feedback. Tell me what works and what does not in the [issues](https://github.com/MaxRebhorn/Scribery/issues).

## How it plays

| | |
|---|---|
| <img src="docs/images/screenshots/fragments.png" alt="Manuscript fragments: normal, charred, water damaged, faded, frozen" width="420"> | **1. Find.** The Gospel is cut into **1,540 manuscripts** of different length and difficulty. They lie in suspicious sand and mud, in amphorae and shipwrecks, in catacombs, graves and frozen caravans. |
| <img src="docs/images/screenshots/press.png" alt="The printing press with letters set" width="420"> | **2. Print.** Lay the fragment on a Scribe's Lectern and set the words, letter by letter in Latin transliteration, with movable letter types in the press. Ink, paper, crank, lever. A wrong word prints smeared. |
| <img src="docs/images/screenshots/translate.png" alt="The translator's desk with English word tiles" width="420"> | **3. Translate.** At the translator's desk you put an English word under every Greek word, from wooden tiles or typed yourself. |
| <img src="docs/images/screenshots/archive.png" alt="The Manuscript Archive" width="420"> | **4. Collect.** The Manuscript Archive shows the Gospel as one long text: Greek, transliteration and your interlinear translation, with gaps for what you still miss. |

You learn the letters, the words and the endings by doing the same small steps again and again. Every mistake costs paper, ink or a wooden tablet, so looking things up pays off.

## New: Form Finder Potion

![Form Finder Potion: water bottle and papyrus scrap in the brewing stand](docs/images/form-finder-recipe.png)

*In the 1.1.0-beta.51 pre-release.* Brew a water bottle with a papyrus scrap. For three minutes, hovering a Greek word at the lectern, press or Translator's Desk
shows its grammatical form, for example *Verb, Imperfect, Active, 3rd person singular*. It does not tell you what the word
means: that part is still yours to work out. Working together, one drinker is enough for everyone at the same station.

## Translate together

Work on the same document at once, at the Translator's Desk or the Printing Press. You see each other's cursor and every change as it happens, so you can help each other with a hard word, or split the job: one sets the letters while the other inks and pulls the lever.

<p align="center">
  <img src="docs/images/translate-together.png" alt="Two players translating a sheet together at the translator's desk" width="80%">
</p>

## What is in the mod

- **Stations:** Scribe's Lectern, Printing Press, Letter Cabinet, Minting Table (casts letter types from iron nuggets), Translator's Desk, Manuscript Archive.
- **The whole Gospel of John** as 1,540 manuscripts with Greek text, transliteration and English glosses.
- **Eight books:** The Scribe's Handbook (given to every player on first join), an alphabet primer, a grammar book and five lexica.
- **The village scribe:** a new villager profession with five trade levels, find pouches and a treasure map. Many villages get a **scribe's house** (plains, taiga, snowy, savanna and desert), and now and then one stands alone in the wild. If another mod replaces the vanilla villages, the mod notices it and builds the houses more often in the wild instead.
- **Places to dig:** catacombs, shipwrecks at sea and in flooded caves, soldiers' graves, frozen caravans and wanderers, buried houses in sand and mud, suspicious sand, mud and ice, amphorae and heaps of shards. Surface structures follow the terrain.
- **Ostraka:** 30 real jokes from the ancient *Philogelos*, in Greek, to translate.
- **Building blocks:** Roman bricks, mosaics (with loaves and Chi-Rho pictures), oil lamps, amphorae and amphora storage.

<p align="center">
  <img src="docs/images/screenshots/handbook.png" alt="The Scribe's Handbook with crafting recipes" width="48%">
  <img src="docs/images/screenshots/alphabet-primer.png" alt="The Greek Alphabet Primer" width="48%">
</p>

## Installation

Requires **Minecraft 1.21.1** and **Java 21**. Download the file for your loader from the [releases page](https://github.com/MaxRebhorn/Scribery/releases) and put it into the `mods` folder.

| Loader | File | Also needed |
|---|---|---|
| NeoForge 21.1.x | `scribery-<version>.jar` | – |
| Fabric Loader 0.16.14 or newer | `scribery-fabric-<version>.jar` | [Fabric API](https://modrinth.com/mod/fabric-api) |

On a server the mod has to be installed on the server **and** on every client. Your first steps are in *The Scribe's Handbook*, which every player gets on first join. A longer walkthrough with all recipes is in the [tutorial](docs/TUTORIAL.md).

## A note on accuracy

**What you can rely on:** the Greek text of the Gospel, its grammar tags and the basic English glosses come from STEPBible (Tyndale House, Cambridge). The glosses are adapted from the Berean Study Bible and were cleaned up automatically for the game.

**What is not checked yet:** the code of this mod was written almost entirely with AI, and so were the wrong answers on the word tiles, the difficulty levels and the game balance. Nobody has gone through them by hand yet, so expect an odd tile now and then. Use the mod as a starter next to a real grammar, not as your only source.

Known gaps and plans are in [`docs/ROADMAP.md`](docs/ROADMAP.md) (in German), designs for single systems in `docs/DESIGN-*.md`. Bug reports are welcome in the [issues](https://github.com/MaxRebhorn/Scribery/issues).

## Questions

**What will I actually learn?** The Greek alphabet and how to read it aloud, the most frequent words of John, and to recognise common endings. The books in the mod explain grammar and forms, but the game itself does not drill them. It is a starter, not a full course.

**Does it work in an existing world?** Yes. Stations, books and the scribe work right away. New structures, finds and scribe's houses only appear in chunks that are generated after you install the mod.

**How do I find a scribe's house?** Visit a village (`/locate structure minecraft:village_plains`), or look for a house in the wild: `/locate structure scribery:wild_scribe_house_plains` (also `_taiga`, `_snowy`, `_savanna`, `_desert`). If another mod replaces the vanilla villages, the houses appear in the wild more often.

## Building from source

The project is a Gradle build with three modules: `core` (game rules without Minecraft), `mod` (shared mod code plus the NeoForge layer) and `fabric` (the Fabric layer, built from the same sources).

```bash
./gradlew build                # both jars: mod/build/libs and fabric/build/libs, plus unit tests
./gradlew :mod:runClient       # Minecraft with the mod on NeoForge
./gradlew :fabric:runClient    # the same on Fabric
./gradlew :mod:runSelftest     # scripted run through the screens, screenshots in run/screenshots
```

Windows users call `gradlew.bat` instead of `./gradlew`.

## Credits and sources

> Greek text, morphology and English glosses: STEPBible Data (TAGNT), created by STEPBible.org based on work at Tyndale House, Cambridge, licensed CC BY 4.0. https://STEPBible.github.io/STEPBible-Data. Glosses adapted from the Berean Study Bible (public domain).

Details, changes to the source data and notes on the licences are in [`docs/CREDITS.md`](docs/CREDITS.md). The wrong answers, difficulty levels and find biomes were generated by this project and are not part of the source.

## License

No license has been chosen for the code yet.
