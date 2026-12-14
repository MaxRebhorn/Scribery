# Coop Press Stock Sync Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development (recommended) or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Two players at the same press always see the same letter stock.

**Architecture:** The shared state (`saveShared`/`loadShared`) carries only the forme. When a client loads another player's forme, it now moves the difference between the old and the new forme into its own case: old letters go back, new letters come out. The invariant `stock + forme = cabinet total` then holds on every client. Commits stay deltas; `Workbench.syncFrom` already shifts base and stock together, so no report is counted twice.

**Tech Stack:** Java 21, JUnit 5, Gradle (`core` module has no Minecraft dependency).

**Spec:** grill-me session of 2026-12-14 (decision 10a): letter stock follows the forme difference in `loadShared`, like paper already does.

## Global Constraints

- Change only `core`; the mod and the server stay as they are.
- The shared format stays `P1` (no new fields).
- Code comments in German, like the rest of the code.

## Review Focus

- Remote page finish: B loads an empty forme and gets all letters back, including worn ones; the cabinet sync a moment later removes the worn ones. Expect a short overcount, never a permanent one.
- A rejected state (`loadShared` returns false) changes no stock.
- Fixed (pre-printed) slots never touch the stock.
- A stock never goes below 0, even when the peer state is inconsistent.
- Peer data with a letter outside the alphabet, a negative ink level or paper on a 0 stock is rejected or clamped.

---

### Task 1: Letter stock follows the other player's forme

**Files:**
- Modify: `core/src/main/java/de/scribery/core/PressSession.java` (`loadShared`)
- Test: `core/src/test/java/de/scribery/core/SharedStateTest.java`

- [ ] **Step 1: Write the failing test** `pressStockFollowsTheOtherPlayersForme`: A takes and places `ARCHĒ`; after `b.loadShared(a.saveShared())`, `b.stock('A') == 3`. A picks up the `A` and returns it to the case; after B loads again, `b.stock('A') == 4`. Loading the same state twice changes nothing. Rename `pressSessionRoundTripsTheSheetButNotTheStock` to `pressSessionRoundTripsTheSheet` and change its stock assertion to `3`.
- [ ] **Step 2: Run** `bash ./gradlew :core:test --tests '*SharedStateTest*'`. Expected: FAIL (`expected 3 but was 4`).
- [ ] **Step 3: Implement** in `loadShared`, after validation and before `loadPage()`: return every non-fixed, non-empty slot to the case. After the new slots are set: take every non-fixed, non-empty slot from the case, clamped at 0.
- [ ] **Step 4: Run** `bash ./gradlew :core:test`. Expected: all tests pass.
- [ ] **Step 5: Commit** `Coop press: letter stock follows the other player's forme`.

### Task 2: Reject peer state that does not fit

**Files:**
- Modify: `core/src/main/java/de/scribery/core/PressSession.java` (`loadShared`)
- Test: `core/src/test/java/de/scribery/core/SharedStateTest.java`

- [ ] **Step 1: Write the failing test** `pressSessionRejectsForeignLettersAndBadInk`: a state with `q` in a slot, and a state with ink level `-7`, are rejected (`false`), and B's `saveShared()` is unchanged. A state with paper on the tray, loaded at paper stock 0, leaves `paperStock() == 0`.
- [ ] **Step 2: Run.** Expected: FAIL.
- [ ] **Step 3: Implement:** slot characters must be `DOT` or in `Translit.ALPHABET`; ink levels in `0..INK_PASSES`; the paper adjustment uses `Math.max(0, …)`.
- [ ] **Step 4: Run** all core tests. Expected: PASS.
- [ ] **Step 5: Commit** `Coop press: reject peer states with foreign letters or bad ink levels`.

### Task 3: Make gradlew executable

- [ ] `git update-index --chmod=+x gradlew`, commit `Build: make gradlew executable`.
