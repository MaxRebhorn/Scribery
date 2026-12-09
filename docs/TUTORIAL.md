# Scribery & Crafts: Tutorial

This tutorial follows one manuscript from the moment you find it to the moment you have translated it.

All crafting pictures below were rendered by the game itself from the recipe files (run `./gradlew :mod:runSelftest` to redo them).

## 1. What you will need

| Station | What it is for |
|---|---|
| **Scribe's Lectern** | You lay a manuscript fragment on it and read it. It is also the work block of the village scribe. |
| **Printing Press** | You set movable letters in the forme, ink them and print the Greek text in Latin letters. |
| **Letter Cabinet** | Stores the letter types, ink and paper the press uses. Put it next to the press. |
| **Minting Table** | Turns iron nuggets into letter types. |
| **Translator's Desk** | You write the English translation under a printed sheet or straight from the manuscript. |
| **Manuscript Archive** | Collects your finished manuscripts. |

Stations that **touch each other** form one workstation. Each station only shows the parts it can reach: a press on its own shows just the forme, a cabinet next to it adds the letters, the ink barrel and the paper. A lectern next to the press adds the manuscript text you are setting. Without a lectern the press works in free mode, you can print any letters you like.

## 2. Crafting recipes

### Scribe's Lectern

![Scribe's Lectern](images/recipes/scribe_lectern.png)

### Printing Press

![Printing Press](images/recipes/printing_press.png)

### Letter Cabinet

![Letter Cabinet](images/recipes/letter_cabinet.png)

### Translator's Desk

![Translator's Desk](images/recipes/translator_desk.png)

### Manuscript Archive

![Manuscript Archive](images/recipes/manuscript_archive.png)

### Minting Table

The Minting Table is built from three small parts: a casting mold, a mini anvil, and a furnace and decorated pot from vanilla.

![Minting Table](images/recipes/minting_table.png)

![Casting Mold](images/recipes/casting_mold.png)
![Mini Anvil](images/recipes/mini_anvil.png)

### Wooden Word Tablets

You need one for every word you translate with a tile. Make them on a **Stonecutter**: one plank (any wood) gives two tablets.

![Wooden Word Tablets](images/recipes/wooden_word_tablet.png)

### Finds you can craft with

Amphora shards and papyrus scraps are things you find (see section 3). They make a few extra items:

![Paper from papyrus scraps](images/recipes/papyrus_paper.png)
![Oil Lamp](images/recipes/oil_lamp.png)
![Amphora Storage](images/recipes/amphora_storage.png)

The Amphora Storage holds nine stacks and works like a shulker box: when you break it, the contents stay inside the item, so you can carry it around full. An amphora storage does not fit into another one.

## 3. Finding manuscripts

Fragments are not sold. You find them:

- in **suspicious sand** (desert) and **suspicious mud** (rivers, beaches, swamps), which you brush like vanilla suspicious sand,
- in **amphorae** and piles of shards, and in **shipwrecks** with amphorae as cargo,
- in **ruins and catacombs** that generate in the world.

What a fragment looks like depends on where it was found: charred, water damaged, faded or frozen. The look does not change how it works.

Every manuscript belongs to a place in the Gospel. Each biome prefers the manuscripts that fit the story of its passage, but any manuscript can turn up anywhere, just less often. So a world with few deserts or swamps still gives you every fragment. Difficulty is a separate property: easy, medium and hard manuscripts are mixed.

## 4. From fragment to translation

1. **Lay the fragment on a lectern** with a right-click. A right-click on the lectern without an item opens it. Sneak and right-click with an empty hand takes the fragment back.
2. **Make letter types.** At the **Minting Table** the furnace has to burn (put fuel in). Put iron nuggets in and take out letter types: one nugget gives two. Pick the letter you want from the list, like at a stonecutter.
3. **Fill the Letter Cabinet.** Right-click it with letter types, ink sacs and paper, or press the two refill buttons on top of the press screen to move them from your inventory. Sneak and right-click with an empty hand gives everything back (the ink comes back as bottles of Diluted Ink).
   - Short of ink sacs? Craft **Diluted Ink** from a water bottle and black dye, charcoal or coal. It fills half as much as an ink sac and you get the bottle back.
4. **Print.** Open the press (next to the cabinet and the lectern). Drag letters from the letter box into the forme, one for every Latin letter of the words on the manuscript. Take the ink roller, roll over the type, put paper on the tray, turn the crank, pull the lever.
   - A wrong word is printed **smeared**. Fix the letters and print again, it costs another sheet of paper.
   - Letter types wear out slowly, so keep spares.
   - When the sheet is right you receive a **Printed Sheet**. Right-click it in your hand to read it.
5. **Translate.** Lay the printed sheet on a **Translator's Desk** and stock the desk with ink, paper and wooden word tablets. Open it:
   - Click a word on the printed sheet (or on the manuscript, if a lectern with the same fragment stands next to the desk). A gap appears below it on the translation sheet.
   - Fill every gap with an English word: drag a **tile** from the boxes (each tile costs one wooden word tablet, also when the answer is wrong), or **click the gap and type** the word yourself (typing costs no tablets). Capital letters do not matter.
   - Click the inkwell. Right words stay, wrong words are smeared and you can try again.
   - A finished translation costs one more sheet of paper and gives you a **Translated Sheet**.
   - **For advanced players:** you can skip the press. Lay the **manuscript itself** on the desk (right-click with the fragment in your hand) and translate straight from the Greek. Every sheet of the manuscript gives you a Translated Sheet and costs one sheet of paper, and the manuscript stays on the desk. Sneak + right-click with an empty hand takes everything back.
   - **Together:** several players can stand at the same desk (or at the same press) and open it. Everyone sees the others' cursor with their name and the tile they are dragging, every change shows up on all screens, and the pen, crank and lever play for everyone. Good for practising: one reads, the other translates. The finished sheet goes to the player who clicked the inkwell last.
6. **Collect.** Put your manuscripts, printed sheets and translated sheets into the **Manuscript Archive**. It shows the Gospel as one long text with gaps for everything you are still missing. The button at the top right switches between all manuscripts and only the ones you found. Filed fragments stay in the archive: click a manuscript's Greek text to take it out, and right-click the archive with it to put it back.

## 5. Books and the scribe

Reading the books is part of learning: letters, endings and words are explained there, and the lexica list the words that occur in the manuscripts. A book can only be opened outside of the work screens, so you have to step away from the press or the desk to look something up.

- You can buy the books from a **village scribe**. His work block is the **Scribe's Lectern**. If a village has no scribe, you can make one: place a **Scribe's Lectern** (not a normal lectern) next to an unemployed villager.
- Every scribe sells the same books, level by level: as a **Novice** the **Greek Alphabet Primer**, the **Grammar Book** and the **Lexicon A-C**; as an **Apprentice** the **Lexicon D-F** and the **Forms Grammar Lexicon**; as a **Journeyman** the **Thematic** and the **Complete Lexicon**.
- He also takes **duplicate** manuscripts you do not need and, at his highest level, sells a map to a ruin.

## 6. Tips

- Print the shortest manuscripts first, so you learn the letters before the long words.
- The press remembers the letters you set. Take them out again when you are done, so your cabinet fills up again.
- Keep paper and ink in the cabinet and on the desk. Without them nothing prints and nothing translates.
- Found a wrong translation, an odd word tile or a bug? Please report it in the [issues](https://github.com/MaxRebhorn/Scribery/issues).

## Candles without bees

Honeycomb is hard to get. Cook **rotten flesh** in a furnace, smoker or campfire to get **Tallow**, then put string above tallow in the crafting grid for a candle. Tallow also burns as fuel, though only very briefly.
