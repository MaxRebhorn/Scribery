# Stitching and Translation XP Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** (1) Let players stitch consecutive manuscript fragments from the Manuscript Archive into one text that press, desk and lectern handle like a single fragment. (2) Give Vanilla XP for press, desk and direct translation work.

**Architecture:** A stitched text gets a deterministic integer index (`STITCH_BASE + start*4 + (count-1)`), so no registry, no new `SheetData` field, and sheets stay valid after the item is dissolved. `Manuscripts.at(index)` builds a composite `Fragment` for it. XP rules and the per-word reward ledger are pure Java in `core` (TDD). The server grants XP in the two existing commit handlers.

**Tech Stack:** Java 21, Gradle, JUnit 5 (core only), Minecraft 1.21.1, NeoForge 21.1 and Fabric.

**Spec:** Decisions from the grill-me session of 2026-12-15 (below, "Global Constraints"). No separate spec file.

## Global Constraints

- XP unit: 100% = `player.getXpNeededForNextLevel()` at award time. Grant with `player.giveExperiencePoints(int)`.
- Stage PRESS (Greek to Latin, press sheet accepted by the server): 50%. Stage DESK (printed sheet translated at the desk): 50%. Stage DIRECT (translated at the desk straight from the manuscript, no printed sheet): 150% + 10% per word the player typed by hand on that page. No cap.
- DIRECT also marks the PRESS and DESK stages as done for the same words. The reverse does not block DIRECT.
- XP once per player and word: ledger key is (text id, stage). A page pays `percent * (new words / page words)`. A stitched page counts its words toward the original texts (P3, P4), never toward "P3+P4".
- Typed count comes from the client. The server clamps it to `0..words on the page`.
- Stitch: only consecutive entries of the manuscript list (list order), 2 to 4 parts. Costs nothing. The parts leave the archive and go into the stitched item. Putting the item into a archive block dissolves it: every part goes back into that archive, and each part is taken out alone again.
- A stitched item has component `MANUSCRIPT` = ids joined with `+`, for example `P3+P4`.
- Commits are thematic. Commit trailer: `Co-Authored-By: Claude Sonnet 5.5 <noreply@anthropic.com>`.
- Test command: `./gradlew :core:test`. Compile check: `./gradlew :mod:compileJava :fabric:compileJava`.

## Review Focus

1. Non-consecutive, single or more than 4 ids: stitch refused, archive unchanged (Task 3, Task 5).
2. `typed` larger than the word count, or negative: clamped, no extra XP (Task 1).
3. Same page done twice: second time pays 0 (Task 2).
4. Stitched page that crosses a text border: XP follows word counts, no rounding drift, no XP for "P3+P4" as an id (Task 3, Task 7).
5. Stitched item placed into an archive that already holds one part: no loss, no duplicate (Task 5).
6. Old saves or foreign items with an unknown id in a stitched item: item is inert, no crash (Task 4).

## File Structure

- Create `core/src/main/java/de/scribery/core/XpRules.java`: percentages and XP maths.
- Create `core/src/main/java/de/scribery/core/RewardLedger.java`: per-word bit string helpers.
- Create `core/src/main/java/de/scribery/core/Stitch.java`: index encoding, validation, word range split.
- Create `mod/src/main/java/de/scribery/ScribeXp.java`: server glue (ledger attachment, award).
- Modify `Manuscripts.java`, `Translation.java`, `ArchiveService.java`, `ArchiveBlock.java`, `ManuscriptFragmentItem.java`, `ModAttachments.java`, `ModNetwork.java`, `client/TileScreen.java`, `client/ArchiveScreen.java`.
- Tests: `core/src/test/java/de/scribery/core/{XpRulesTest,RewardLedgerTest,StitchTest}.java`.

---

### Task 0: Branch

- [ ] **Step 1:** `git switch -c Stitching-and-Translation-XP` from `Architeture-Improvement-and-Bugfixing` (the per-block archive code is not in `main` yet).
- [ ] **Step 2:** Commit this plan: `docs: plan for stitching and translation XP`.

### Task 1: XP rules (core)

**Files:** Create `XpRules.java`, test `XpRulesTest.java`.

**Interfaces:**
- Produces: `enum XpRules.Stage { PRESS, DESK, DIRECT }`
- Produces: `static double XpRules.percent(Stage stage, int typedWords)`: PRESS 0.5, DESK 0.5, DIRECT `1.5 + 0.1 * typedWords`. Negative `typedWords` count as 0.
- Produces: `static int XpRules.xp(int levelNeed, double percent, int freshWords, int pageWords)`: `Math.round(levelNeed * percent * freshWords / pageWords)`; 0 when `pageWords <= 0`, `freshWords <= 0` or `levelNeed <= 0`.
- Produces: `static int XpRules.clampTyped(int typed, int pageWords)`: result in `0..pageWords`.

- [ ] **Step 1: Failing tests** in `XpRulesTest`:
  - `percent(PRESS,0)==0.5`, `percent(DESK,9)==0.5`, `percent(DIRECT,0)==1.5`, `percent(DIRECT,5)==2.0`, `percent(DIRECT,-3)==1.5` (delta 1e-9).
  - `xp(100, 0.5, 10, 10)==50`, `xp(100, 0.5, 5, 10)==25`, `xp(7, 0.5, 10, 10)==4` (rounds), `xp(100,1.5,0,10)==0`, `xp(100,1.5,3,0)==0`, `xp(0,1.5,3,10)==0`.
  - `clampTyped(99,12)==12`, `clampTyped(-1,12)==0`, `clampTyped(4,12)==4`.
- [ ] **Step 2:** Run `./gradlew :core:test --tests '*XpRulesTest'`. Expected: FAIL (class missing).
- [ ] **Step 3:** Implement the three methods and the enum.
- [ ] **Step 4:** Run the same command. Expected: PASS.
- [ ] **Step 5:** Commit `feat(core): XP rules for translation stages`.

### Task 2: Reward ledger (core)

**Files:** Create `RewardLedger.java`, test `RewardLedgerTest.java`.

A ledger value is a string of `'0'`/`'1'`, one char per word of one text. It grows on demand.

**Interfaces:**
- Produces: `static int RewardLedger.fresh(String bits, int first, int count)`: number of words in `[first, first+count)` not yet marked. Missing chars count as unmarked. `bits` may be null.
- Produces: `static String RewardLedger.mark(String bits, int first, int count)`: new string with that range set to `'1'`, padded with `'0'`.

- [ ] **Step 1: Failing tests:**
  - `fresh(null,0,5)==5`; `mark(null,2,3)` equals `"00111"`; `fresh("00111",0,5)==2`; `fresh("00111",3,10)==0` hmm: words beyond the string count as fresh, so assert `fresh("00111",3,4)==2` (word 3,4 marked, 5,6 fresh).
  - Marking the same range twice returns the same string (idempotent).
  - Page done twice: `fresh(mark(null,0,8),0,8)==0` (Review Focus 3).
- [ ] **Step 2:** Run with `--tests '*RewardLedgerTest'`. Expected: FAIL.
- [ ] **Step 3:** Implement with a `StringBuilder`.
- [ ] **Step 4:** Run. Expected: PASS.
- [ ] **Step 5:** Commit `feat(core): per-word reward ledger`.

### Task 3: Stitch index and word split (core)

**Files:** Create `Stitch.java`, test `StitchTest.java`.

**Interfaces:**
- Produces: `static final int Stitch.BASE = 200_000`, `static final int Stitch.MAX_PARTS = 4`.
- Produces: `static boolean Stitch.isStitch(int index)`: `index >= BASE`.
- Produces: `static int Stitch.encode(int start, int count, int total)`: `BASE + start*MAX_PARTS + (count-1)`, or -1 when `count < 2`, `count > MAX_PARTS`, `start < 0` or `start + count > total`.
- Produces: `static int[] Stitch.decode(int index)`: `{start, count}`.
- Produces: `record Stitch.Slice(int part, int firstWord, int words)` and `static List<Slice> Stitch.split(int[] partWordCounts, int first, int count)`: breaks the word range `[first, first+count)` of the joined text into slices per part (part index within the stitch, first word inside that part, number of words). Empty slices are left out.

- [ ] **Step 1: Failing tests:**
  - `encode(3,2,100)` round-trips through `decode` to `{3,2}`; `encode(0,4,4)` is valid; `encode(0,1,10)==-1`; `encode(0,5,10)==-1`; `encode(98,3,100)==-1`; `encode(-1,2,10)==-1` (Review Focus 1).
  - Distinct inputs give distinct indexes: all `(start in 0..50, count in 2..4)` pairs unique.
  - `split(new int[]{10,6}, 8, 5)` equals `[Slice(0,8,2), Slice(1,0,3)]`; sum of words equals 5 (Review Focus 4). `split(new int[]{10,6}, 0, 10)` equals `[Slice(0,0,10)]`.
- [ ] **Step 2:** Run with `--tests '*StitchTest'`. Expected: FAIL.
- [ ] **Step 3:** Implement. `split` walks the parts with a running offset.
- [ ] **Step 4:** Run. Expected: PASS.
- [ ] **Step 5:** Commit `feat(core): stitch index scheme and word range split`.

### Task 4: Composite fragments in `Manuscripts`

**Files:** Modify `mod/.../Manuscripts.java`, `ManuscriptFragmentItem.java`, `Translation.java`.

**Interfaces:**
- Consumes: Task 3 `Stitch`.
- Produces: `static int Manuscripts.stitchIndex(List<String> ids)`: ids looked up with `indexOf`; they must be consecutive and ascending in list order; returns `Stitch.encode(...)` or -1.
- Produces: `static List<String> Manuscripts.stitchIds(int index)`: ids of the parts (list order); empty if `index` is not a valid stitch.
- Changes: `has(int)`, `at(int)`, `indexOf(String)` accept stitch indexes and ids with `+` (`indexOf("P3+P4")` returns the stitch index, -1 for unknown or non-consecutive). `at` builds the composite `Fragment` once and caches it in a map: id `P3+P4`, ref first ref joined with last ref by an en dash, chapter of the first part, words, tileWords and morph concatenated.
- Produces: `static int Translation.firstWord(int fragment, int page)`: number of words on all pages before `page`. Move the loop out of `Translation.isCorrect` and call it there. Same for `ArchiveService.sheetItem` loop.
- Changes: `ManuscriptFragmentItem.inventoryTick` and `appendHoverText` return early when the id contains `+` (no FoundLog entry for a stitched id; the hover text lists the part ids instead).

- [ ] **Step 1:** Implement the Manuscripts changes. Check order in `has`/`at`: stitch first, then ostraka, then plain. Workbench keeps working because `index >= OSTRAKA_BASE` skips the `floorMod` (`client/Workbench.java:56`).
- [ ] **Step 2:** Implement `Translation.firstWord` and use it.
- [ ] **Step 3:** Guard the two item methods (Review Focus 6: an unknown part id gives `indexOf == -1`, so `use()` passes).
- [ ] **Step 4:** Run `./gradlew :mod:compileJava :fabric:compileJava :core:test`. Expected: BUILD SUCCESSFUL, all core tests pass.
- [ ] **Step 5:** Commit `feat: composite fragments for stitched texts`.

### Task 5: Stitch and dissolve on the server

**Files:** Modify `ArchiveService.java`, `ArchiveBlock.java`, `ModNetwork.java`.

**Interfaces:**
- Consumes: Task 4 `Manuscripts.stitchIndex`, `Manuscripts.stitchIds`.
- Produces: `static ItemStack ArchiveService.stitch(ArchiveBlockEntity archive, List<String> ids)`: returns the stitched item (`ManuscriptFragmentItem.of(String.join("+", ids))`) or null when `Manuscripts.stitchIndex(ids) < 0` or any id is not stored (`archive.isStored`). On success it takes every part out with `archive.take`. Nothing changes on failure.
- Produces: `static void ArchiveService.unstitch(ArchiveBlockEntity archive, ServerPlayer player, List<String> ids)`: for each id not yet stored, `storeFragment(archive, player, id)`; an id already stored stays one copy (the extra part is lost, with a message "Duplicate parts stay in the archive.", Review Focus 5).
- Produces: packet `ModNetwork.StitchFragments(BlockPos pos, List<String> ids)` (client to server). Handler checks reach (`REACH_SQR`), calls `ArchiveBlock.archiveFor`, `stitch`, then `sync`, gives the item (`getInventory().add`, else `drop`), plays the page-turn sound. Register next to `TakeFragment`.
- Changes: `ArchiveBlock.useItemOn`: when `fragment` and the id contains `+`, take the dissolve path before `registerFragment`: `unstitch`, shrink the held item (unless creative), message "The stitched text falls apart into its parts.", `sync`, return CONSUME.

- [ ] **Step 1:** Add the packet record, codec (`BlockPos.STREAM_CODEC`, `STRING_UTF8.apply(list(MAX_PARTS))`) and registration.
- [ ] **Step 2:** Add `stitch` and `unstitch`. Bound the id list to `Stitch.MAX_PARTS` before any lookup.
- [ ] **Step 3:** Add the dissolve branch to `ArchiveBlock`.
- [ ] **Step 4:** Run the compile check. Expected: BUILD SUCCESSFUL.
- [ ] **Step 5:** Commit `feat: stitch fragments in the archive, dissolve on return`.

### Task 6: Stitch UI in the archive screen

**Files:** Modify `client/ArchiveScreen.java`, `client/ClientArchive.java` if needed.

**Interfaces:**
- Consumes: `ModNetwork.StitchFragments`, `ClientArchive.stored(String key)`.
- Behaviour: Shift-click on a stored Greek entry (the same hit test as the take-out click at `ArchiveScreen.java:643-650`) marks or unmarks it; a marked entry gets a visible frame. A button "Stitch" (same style as the `toggleBox` button) shows when 2 to 4 entries are marked and `Manuscripts.stitchIndex(markedIds) >= 0`; a click sends `StitchFragments(archivePos, markedIds)` and clears the marks. Tooltip when the marks are not consecutive: "Only neighbouring texts can be stitched."
- [ ] **Step 1:** Implement marks (`Set<String>` ordered by list index) and the button.
- [ ] **Step 2:** Compile check. Expected: BUILD SUCCESSFUL.
- [ ] **Step 3:** Commit `feat(client): mark and stitch texts in the archive screen`.

### Task 7: XP ledger and award on the server

**Files:** Create `mod/.../ScribeXp.java`; modify `ModAttachments.java`.

**Interfaces:**
- Consumes: `XpRules`, `RewardLedger`, `Stitch.split`, `Manuscripts.stitchIds`, `Translation.firstWord`, `Translation.pageLines`.
- Produces: `ModAttachments.XP_WORDS`: `PlayerData<Map<String,String>>`, name `"xp_words"`, codec `Codec.unboundedMap(Codec.STRING, Codec.STRING)`. Key = `textId + ":" + stage.name()`, value = ledger bits.
- Produces: `static int ScribeXp.award(ServerPlayer player, int fragment, int page, XpRules.Stage stage, int typed)`: returns the XP given.
  1. `words` = word count of the page (`PageText.words(Translation.pageLines(fragment, page)).size()`); stop with 0 when 0.
  2. `first = Translation.firstWord(fragment, page)`. Build `parts` (a plain fragment is one part: its own id, all its words; a stitch is `Manuscripts.stitchIds`), and per-part word counts. `Stitch.split` gives the slices.
  3. `fresh` = sum of `RewardLedger.fresh` over slices for this stage. Pay: `XpRules.xp(player.getXpNeededForNextLevel(), XpRules.percent(stage, XpRules.clampTyped(typed, words)), fresh, words)` once for the whole page (no rounding per part).
  4. Mark every slice for the stage; for DIRECT also for PRESS and DESK. Save the map. Call `player.giveExperiencePoints(xp)` when `xp > 0`. Ostraka (`index >= OSTRAKA_BASE`) give no XP: return 0.
- [ ] **Step 1:** Add the attachment. Confirm the lazy `Platform.playerData` copy-on-death behaviour matches `FOUND` (read `NeoPlatform`/`FabricPlatform` `playerData`; XP progress must survive death).
- [ ] **Step 2:** Implement `award`.
- [ ] **Step 3:** Compile check. Expected: BUILD SUCCESSFUL.
- [ ] **Step 4:** Commit `feat: translation XP ledger and award`.

### Task 8: Wire XP into the commit handlers

**Files:** Modify `ModNetwork.java` (`CommitDesk`, `commitDesk`, `commit`), `client/TileScreen.java`.

**Interfaces:**
- Changes: `CommitDesk` gets a last field `int typed` (codec `VAR_INT`). Protocol change: client and server must run the same build; mention it in the release notes.
- Behaviour server, `commitDesk`: after the sheet is put in the tray (end of the finished branch) call `ScribeXp.award(player, sheet.fragment(), sheet.page(), direct ? DIRECT : DESK, p.typed())`. Show the amount in the action bar only when `xp > 0`: "+N XP".
- Behaviour server, `commit(CommitCabinet)`: for every sheet that passes `matchesPage` with `s.fragment() != -1`, call `ScribeXp.award(player, s.fragment(), s.page(), PRESS, 0)` after the sheet is made.
- Client: `TileScreen.commit(english, lines, page)` takes a fourth argument `typed`: at the finishing call (`TileScreen.java:252`) count the slots of the finished page that `session.typed(i) != null`; all other calls pass 0. The count must be read before the session moves to the next page.

- [ ] **Step 1:** Change the packet and the client count.
- [ ] **Step 2:** Add the two award calls.
- [ ] **Step 3:** Run `./gradlew :mod:compileJava :fabric:compileJava :core:test`. Expected: BUILD SUCCESSFUL, all tests pass.
- [ ] **Step 4:** Commit `feat: grant XP for press, desk and direct translation`.

### Task 9: Check in game, then open the PR

- [ ] **Step 1:** Run the in-game list: stitch P-n and P-n+1, put the item on lectern, desk and press; translate one page of each path and read the XP bar change; repeat the same page and see 0 XP; direct translation with 0 and 3 typed words (150% and 180% of one level for a full fresh page); dissolve the stitch into an archive that already holds one part; stitch with non-consecutive marks (button hidden); death keeps the ledger.
- [ ] **Step 2:** `gh pr create --base Architeture-Improvement-and-Bugfixing` (or `main` after that PR is merged). Description ends with `🤖 Generated with [Claude Code](https://claude.com/claude-code)`.

## Self-Review Notes

- Spec coverage: stitch (Tasks 3-6), XP stages and rules (Tasks 1, 7, 8), farm protection (Tasks 2, 7), typed bonus without cap (Tasks 1, 8), dissolve on return (Task 5).
- Assumption to confirm: "stitched items last until put back into the archive" means the parts leave the archive when stitched (no duplication). If the parts must stay in the archive, Task 5 `stitch` skips `archive.take` and the item becomes a copy.
- Known limits: stitched sheets are not filed in the archive (`registerSheet` refuses an index above the manuscript list); only the player who commits the page gets XP in coop; client reports `typed`.
