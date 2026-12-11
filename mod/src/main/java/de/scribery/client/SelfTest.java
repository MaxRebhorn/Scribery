package de.scribery.client;

import java.util.ArrayDeque;
import java.util.Deque;

import org.slf4j.Logger;

import com.mojang.logging.LogUtils;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;

/**
 * Selbsttest fuer die Entwicklung (gradlew :mod:runSelftest): oeffnet die Presse ohne Welt,
 * spielt einen festen Ablauf ueber dieselben Klick-Wege wie die Maus, speichert Screenshots
 * nach run/screenshots und beendet das Spiel. Aktiv nur mit -Dscribery.selftest=true.
 */
final class SelfTest {
    private static final Logger LOG = LogUtils.getLogger();
    private static final boolean ENABLED = Boolean.getBoolean("scribery.selftest");

    private record Step(int waitTicks, Runnable action) {}

    private static final Deque<Step> steps = new ArrayDeque<>();
    private static boolean started;
    private static int wait = 40;
    private static PressScreen screen;

    private SelfTest() {}

    static void tick() {
        if (!ENABLED) return;
        Minecraft mc = Minecraft.getInstance();
        if (!started) {
            if (mc.getOverlay() != null || mc.screen == null) return;
            if (wait-- > 0) return;
            started = true;
            screen = new PressScreen();
            mc.setScreen(screen);
            script(mc);
            wait = steps.peek().waitTicks();
            return;
        }
        if (wait-- > 0) return;
        Step step = steps.poll();
        if (step == null) return;
        try {
            step.action().run();
        } catch (RuntimeException e) {
            LOG.error("[selftest] Schritt fehlgeschlagen", e);
            mc.stop();
            return;
        }
        wait = steps.isEmpty() ? 0 : steps.peek().waitTicks();
    }

    private static void then(int waitTicks, Runnable action) {
        steps.add(new Step(waitTicks, action));
    }

    private static void shot(Minecraft mc, String name) {
        then(4, () -> {
            Screenshot.grab(mc.gameDirectory, "selftest-" + name + ".png", mc.getMainRenderTarget(), msg -> { });
            LOG.info("[selftest] Screenshot {}", name);
        });
    }

    private static void setWord(int firstSlot, String letters) {
        then(0, () -> {
            for (int i = 0; i < letters.length(); i++) {
                screen.debugClickLetter(letters.charAt(i));   // druecken ...
                screen.debugReleaseOnSlot(firstSlot + i);     // ... ziehen und loslassen
            }
        });
    }

    private static void inkPaperCrank(Minecraft mc, String shotAfterFirstPass) {
        then(0, () -> {
            screen.debugClick("barrel");
            screen.debugRollAcross(true);
        });
        if (shotAfterFirstPass != null) shot(mc, shotAfterFirstPass);
        then(0, () -> {
            screen.debugRollAcross(false);
            screen.debugClick("barrel");
            screen.debugClick("paper_stock");
            screen.debugClick("paper_tray");
        });
    }

    private static final String[] RECIPES = { "wooden_word_tablet", "papyrus_paper", "amphora_storage", "casting_mold", "mini_anvil",
            "oil_lamp", "minting_table", "scribe_lectern", "printing_press", "letter_cabinet", "translator_desk", "manuscript_archive" };

    /** Ein Tag-Eintrag steht fuer irgendein Mitglied; fuer das Bild nehmen wir ein bekanntes. */
    private static net.minecraft.world.item.ItemStack recipeStack(com.google.gson.JsonObject ing) {
        String id;
        if (ing.has("item")) {
            id = ing.get("item").getAsString();
        } else {
            id = switch (ing.get("tag").getAsString()) {
                case "minecraft:planks" -> "minecraft:oak_planks";
                case "minecraft:candles" -> "minecraft:candle";
                case "minecraft:wooden_slabs" -> "minecraft:oak_slab";
                case "minecraft:signs" -> "minecraft:oak_sign";
                default -> "minecraft:barrier";
            };
        }
        return new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                net.minecraft.resources.ResourceLocation.parse(id)));
    }

    private static void recipes(Minecraft mc) {
        for (String name : RECIPES) {
            then(0, () -> {
                com.google.gson.JsonObject r;
                try (var in = SelfTest.class.getResourceAsStream("/data/scribery/recipe/" + name + ".json")) {
                    r = com.google.gson.JsonParser.parseReader(new java.io.InputStreamReader(in, java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
                } catch (java.io.IOException e) {
                    throw new IllegalStateException(e);
                }
                net.minecraft.world.item.ItemStack[] grid = new net.minecraft.world.item.ItemStack[9];
                if (r.has("pattern")) {
                    var pattern = r.getAsJsonArray("pattern");
                    var key = r.getAsJsonObject("key");
                    for (int row = 0; row < pattern.size(); row++) {
                        String line = pattern.get(row).getAsString();
                        for (int col = 0; col < line.length(); col++) {
                            char c = line.charAt(col);
                            if (c != ' ') grid[row * 3 + col] = recipeStack(key.getAsJsonObject(String.valueOf(c)));
                        }
                    }
                } else if (r.has("ingredients")) {
                    int i = 0;
                    for (var e : r.getAsJsonArray("ingredients")) grid[i++] = recipeStack(e.getAsJsonObject());
                }
                // Steinsaege: ein Gegenstand hinein, das Ergebnis rechts
                var cut = r.has("ingredient") ? recipeStack(r.getAsJsonObject("ingredient")) : null;
                var res = r.getAsJsonObject("result");
                var result = new net.minecraft.world.item.ItemStack(net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                        net.minecraft.resources.ResourceLocation.parse(res.get("id").getAsString())), res.has("count") ? res.get("count").getAsInt() : 1);
                mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal(name)) {
                    @Override
                    public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
                        g.fill(0, 0, width, height, 0xFF202024);
                        g.pose().pushPose();
                        g.pose().translate(10, 10, 0);
                        g.blit(net.minecraft.resources.ResourceLocation.withDefaultNamespace("textures/gui/container/" + (cut != null ? "stonecutter" : "crafting_table") + ".png"),
                                0, 0, 0, 0, 176, 78);
                        for (int i = 0; i < 9; i++) {
                            if (grid[i] != null) g.renderItem(grid[i], 30 + (i % 3) * 18, 17 + (i / 3) * 18);
                        }
                        if (cut != null) g.renderItem(cut, 20, 33);
                        int rx = cut != null ? 143 : 124, ry = cut != null ? 33 : 35;
                        g.renderItem(result, rx, ry);
                        g.renderItemDecorations(font, result, rx, ry);
                        g.pose().popPose();
                    }
                });
            });
            shot(mc, "recipe-" + name);
        }
    }

    private static final String[] LEXICA = { "greek_lexicon_a_c", "greek_lexicon_d_f", "thematic_greek_lexicon",
            "greek_forms_grammar_lexicon", "complete_greek_lexicon" };

    /** Jede Doppelseite jedes Lexikons fotografieren und den gezeichneten Text mitschreiben (nach lexdump/). */
    private static void lexica(Minecraft mc) {
        for (String id : LEXICA) {
            var pages = BookText.paginate(mc.font, BookText.read(id));
            StringBuilder dump = new StringBuilder();
            for (int p = 0; p < pages.size(); p++) {
                dump.append("=== ").append(p).append((char) 10);
                for (BookText.Drawn d : pages.get(p).items()) {
                    if (d.text() == null) continue;
                    StringBuilder line = new StringBuilder();
                    d.text().accept((i, style, cp) -> { line.appendCodePoint(cp); return true; });
                    dump.append(line).append((char) 10);
                }
            }
            try {
                var dir = mc.gameDirectory.toPath().resolve("lexdump");
                java.nio.file.Files.createDirectories(dir);
                java.nio.file.Files.writeString(dir.resolve(id + ".txt"), dump);
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
            LOG.info("[selftest] Lexikon {}: {} Seiten", id, pages.size());
            then(0, () -> mc.setScreen(new BookScreen(id, BookText.read(id))));
            for (int p = 0; p < pages.size(); p += 2) {
                int page = p;
                then(0, () -> ((BookScreen) mc.screen).goTo(page));
                then(2, () -> Screenshot.grab(mc.gameDirectory, String.format("lex-%s-%04d.png", id, page), mc.getMainRenderTarget(), msg -> { }));
            }
        }
        then(60, () -> mc.stop());
    }

    /** Das Fragefenster des Schreibers ohne Welt: Rahmen, Texte, Blase und Figur (ohne Inventar und Server). */
    private static void askWindow(Minecraft mc) {
        AskBubble bubble = new AskBubble();
        String[] word = {""};
        var preview = new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal("Ask the Scribe")) {
            @Override
            public void tick() {
                bubble.tick();
            }

            @Override
            public void renderBackground(net.minecraft.client.gui.GuiGraphics g, int x, int y, float t) {
                g.fill(0, 0, width, height, 0xFF30302E);
                int left = (width - 276) / 2 + 100, top = (height - 166) / 2;
                ScribeAskScreen.panel(g, left, top, 176, 166);
                var slot = net.minecraft.resources.ResourceLocation.withDefaultNamespace("container/slot");
                g.blitSprite(slot, left + 7, top + 30, 18, 18);
                for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) g.blitSprite(slot, left + 7 + c * 18, top + 83 + r * 18, 18, 18);
                for (int c = 0; c < 9; c++) g.blitSprite(slot, left + 7 + c * 18, top + 141, 18, 18);
                g.pose().pushPose();
                g.pose().translate(left, top, 0);
                ScribeAskScreen.labels(g, font, title, net.minecraft.network.chat.Component.literal("Inventory"));
                g.pose().popPose();
                ScribeAskScreen.ghostEmerald(g, left + 8, top + 31);
                bubble.render(g, font, left, top, !word[0].isEmpty());
            }

            @Override
            protected void init() {
                int left = (width - 276) / 2 + 100, top = (height - 166) / 2;
                var input = new net.minecraft.client.gui.components.EditBox(font, left + 29, top + 30, 102, 18, title);
                input.setHint(net.minecraft.network.chat.Component.literal("e.g. pothen")
                        .withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
                input.setValue(word[0]);
                addRenderableWidget(input);
                addRenderableWidget(net.minecraft.client.gui.components.Button.builder(
                        net.minecraft.network.chat.Component.literal("Ask"), b -> { }).bounds(left + 135, top + 30, 34, 18).build());
                addRenderableWidget(net.minecraft.client.gui.components.Button.builder(
                        net.minecraft.network.chat.Component.literal("Trades"), b -> { }).bounds(left + 125, top + 4, 44, 14).build());
            }
        };
        then(5, () -> {
            mc.setScreen(preview);
            bubble.say(mc.font, "You know I don't translate for free, right?");
        });
        then(30, () -> { });
        shot(mc, "ask-1-greeting");
        then(5, () -> {
            var lookup = de.scribery.AskService.words();
            word[0] = "pothen";
            preview.resize(mc, preview.width, preview.height);
            bubble.say(mc.font, de.scribery.core.WordLookup.say(lookup.find(word[0]), de.scribery.core.ScribeLines.OPENERS.get(0)));
        });
        then(60, () -> { });
        shot(mc, "ask-2-answer");
        then(2, () -> {
            for (int i = 0; i < 10; i++) bubble.pokeHat(mc.font);
        });
        then(45, () -> { });
        shot(mc, "ask-3-hat-off");
        then(20, () -> mc.stop());
    }

    /** Presse mit den Haenden zweier erfundener Mitspieler. */
    private static void coopPreview(Minecraft mc) {
        then(0, () -> {
            var press = new PressScreen(new Workbench(0));
            mc.setScreen(press);
            int[] f = UiLayout.get().rect("forme");
            press.debugRemote("Alex", f[0] + f[2] / 3, f[1] + f[3] / 2, "roller");
            press.debugRemote("Sam", f[0] + f[2] * 3 / 4, f[1] + f[3] + 30, "sort:E");
        });
        shot(mc, "coop-hands");
        then(0, () -> {
            var bench = new Workbench(0);
            var press = new PressScreen(bench);
            mc.setScreen(press);
            var greek = bench.press.sheets().get(0).stream().map(w -> bench.fragment.words().get(w).greek()).toList();
            int[] w = FragmentLayout.fit(mc.font, greek, UiLayout.get().rect("fragment")).words()[Math.min(2, greek.size() - 1)];
            press.debugMouse(w[0] + w[2] / 2, w[1] + 4);
            press.debugRemote("Alex", 0, 0, "|sight");   // der Mitspieler hat getrunken
        });
        shot(mc, "form-finder");
        then(0, () -> { StationScreen.debugTray = 2; });
        shot(mc, "tray-press");
        then(0, () -> {
            var bench = new Workbench(0);
            mc.setScreen(new TileScreen(bench));
        });
        shot(mc, "tray-desk");
        then(0, () -> { StationScreen.debugTray = -1; });
        then(20, () -> mc.stop());
    }

    private static void script(Minecraft mc) {
        if (new java.io.File(mc.gameDirectory, "coop.flag").exists()) {   // nur die Haende der Mitspieler
            coopPreview(mc);
            return;
        }
        if (new java.io.File(mc.gameDirectory, "ask.flag").exists()) {   // nur das Fragefenster
            askWindow(mc);
            return;
        }
        if (new java.io.File(mc.gameDirectory, "lexicon.flag").exists()) {   // nur die Lexika durchblaettern
            lexica(mc);
            return;
        }
        shot(mc, "01-start");

        // Presse. Ein Bogen: Zeile 1 EN ARCHĒ ĒN, Zeile 2 HO LOGOS. LOGOS zuerst falsch (Z statt S).
        // Zeile 2 beginnt bei Slot lineSlots (nicht fest 16), das Wort steht ab dem dritten Slot der Zeile
        final int row2 = UiLayout.get().lineSlots + 3;
        setWord(3, "ARCHĒ");
        setWord(row2, "LOGOZ");
        shot(mc, "02-set");
        inkPaperCrank(mc, "03-inked-once");
        shot(mc, "04-inked-paper");
        then(0, () -> screen.debugClick("crank"));
        then(16, () -> screen.debugClick("lever"));
        then(4, () -> { });
        shot(mc, "05-platen-down");
        then(8, () -> { });
        shot(mc, "06-smudged");
        then(0, () -> {
            screen.debugClickSlot(row2 + 4); // Z greifen
            screen.debugReleaseOnCase();     // ueber der Box loslassen
            screen.debugClickLetter('S');
            screen.debugReleaseOnSlot(row2 + 4);
        });
        inkPaperCrank(mc, null);
        then(0, () -> screen.debugClick("crank"));
        then(16, () -> screen.debugClick("lever"));
        then(12, () -> { });
        shot(mc, "07-proof-ok");
        then(40, () -> { });
        shot(mc, "08-press-complete");

        // Uebersetzen. Das Blatt ist leer; ein Klick auf ein Wort schreibt es hin und sein Slot entsteht.
        then(0, () -> mc.setScreen(new TileScreen(screen.bench)));
        shot(mc, "09-tiles-start");
        then(0, () -> {
            TileScreen t = (TileScreen) mc.screen;
            t.debugPick(0, true);    // im Manuskript angeklickt
            t.debugPick(1, true);
            t.debugPick(2, false);   // auf dem gedruckten Bogen angeklickt
        });
        shot(mc, "10-tiles-three-picked");
        then(0, () -> {
            TileScreen t = (TileScreen) mc.screen;
            t.debugPick(3, false);
            t.debugPick(4, true);
            t.debugPlace("in", 0);
            t.debugPlace("beginning", 1);
            t.debugPlace("was", 2);
            t.debugPlace("the", 3);
            t.debugPlace("words", 4);    // falsch: words statt word
        });
        shot(mc, "11-tiles-placed");
        then(0, () -> ((TileScreen) mc.screen).debugClickQuill());
        then(12, () -> { });
        shot(mc, "12-tiles-writing");
        then(24, () -> { });
        shot(mc, "13-tiles-smudged");
        then(0, () -> {
            TileScreen t = (TileScreen) mc.screen;
            t.debugType(4, "Word");   // von Hand getippt, Gross-/Kleinschreibung egal
            t.debugClickQuill();
        });
        then(14, () -> { });
        shot(mc, "14-tiles-fair-copy");
        then(40, () -> { });
        shot(mc, "15-tiles-complete");

        // Translator's Desk nur mit dem Manuskript (kein gedruckter Bogen), dazu der Zeiger eines zweiten Spielers
        then(0, () -> {
            Workbench direct = Workbench.forManuscript(0, net.minecraft.core.BlockPos.ZERO, 8, 99);
            mc.setScreen(new TileScreen(direct));
        });
        shot(mc, "15a-desk-manuscript-only");
        then(0, () -> {
            TileScreen t = (TileScreen) mc.screen;
            t.debugPick(0, true);
            t.debugPick(1, true);
            t.debugPlace("in", 0);
            t.debugRemote("other", "Ruth", 150, 110, "tile:3");
        });
        shot(mc, "15b-desk-two-cursors");
        then(0, () -> ((TileScreen) mc.screen).bench.deskPos = null);
        then(0, () -> mc.setScreen(new TileScreen(Workbench.forManuscript(0, net.minecraft.core.BlockPos.ZERO, 8, 99))));
        then(0, () -> ((TileScreen) mc.screen).debugHover("t_box_0"));
        shot(mc, "16a-desk-tooltip-tiles");
        then(0, () -> ((TileScreen) mc.screen).debugHover("t_quill"));
        shot(mc, "16b-desk-tooltip-quill");
        then(0, () -> {
            TileScreen t = (TileScreen) mc.screen;
            t.debugMouse(0, 0);
            t.debugPaper(0);
        });
        shot(mc, "16c-desk-no-paper");
        then(0, () -> ((TileScreen) mc.screen).debugHoverStock(1));
        shot(mc, "16e-desk-stock-tooltip");
        then(0, () -> ((TileScreen) mc.screen).bench.deskPos = null);
        then(0, () -> mc.setScreen(new TileScreen(Workbench.forManuscript(0, net.minecraft.core.BlockPos.ZERO, 0, 99))));
        shot(mc, "16d-desk-no-ink");
        then(0, () -> ((TileScreen) mc.screen).bench.deskPos = null);
        then(0, () -> ((TileScreen) mc.screen).bench.deskPos = null);   // sonst meldet das Schliessen an einen Server, den es hier nicht gibt

        // Die echten Manuskripte: laden, in Boegen aufteilen, Plaettchen bauen
        then(0, () -> {
            var real = de.scribery.Manuscripts.loadReal();
            var ui = UiLayout.get();
            int sheets = 0;
            for (var f : real) {
                var press = new de.scribery.core.PressSession(f.words(), ui.lineSlots, ui.rows, ui.maxWordsPerLine, 16, 8, 0, new java.util.Random(1));
                sheets += press.pageCount();
                for (var page : press.sheets()) {
                    de.scribery.core.TileSession.tilesFor(f.tileWords(), page, 1L, 3);
                }
            }
            LOG.info("[selftest] echte Manuskripte: {} mit {} Boegen", real.size(), sheets);
            if (real.size() != 1540) throw new IllegalStateException("erwartet 1540 Manuskripte, geladen " + real.size());
        });

        // Ein langes echtes Manuskript (P6, Joh 1,5) in der Presse und auf dem Pult
        then(0, () -> {
            de.scribery.Manuscripts.useReal();
            mc.setScreen(new PressScreen(new Workbench(5, Stations.DEBUG)));
        });
        shot(mc, "17-long-manuscript");
        then(0, () -> mc.setScreen(new LecternScreen(new Workbench(5, new Stations(true, false, false, false)))));
        shot(mc, "18-lectern-screen");

        // Das Buch: Titelseite, ein langer Abschnitt, eine Tabelle
        // Jedes Buch, das eine Textdatei hat, muss sich setzen lassen
        then(0, () -> {
            for (String id : new String[] { "scribes_handbook", "greek_alphabet_primer", "greek_grammar_book", "greek_lexicon_a_c", "greek_lexicon_d_f",
                    "thematic_greek_lexicon", "greek_forms_grammar_lexicon", "complete_greek_lexicon" }) {
                if (!BookText.exists(id)) continue;
                var all = BookText.paginate(mc.font, BookText.read(id));
                LOG.info("[selftest] Buch {}: {} Seiten", id, all.size());
                // Layout-Pruefung: nichts darf ueber den unteren oder rechten Rand der Seite hinausragen
                int bad = 0;
                for (int p = 0; p < all.size(); p++) {
                    for (BookText.Drawn d : all.get(p).items()) {
                        if (d.text() == null) continue;
                        float h = BookText.LINE * Math.max(1f, d.scale());
                        float w = mc.font.width(d.text()) * d.scale();
                        if (d.y() + h > BookText.HEIGHT + 1 || d.x() + w > BookText.WIDTH + 1) {
                            if (bad++ < 5) LOG.warn("[selftest] Layout-Fehler {} Seite {}: y={} x={} breit={} \"{}\"", id, p + 1, d.y(), d.x(), Math.round(w), preview(d.text()));
                        }
                    }
                }
                if (bad > 0) LOG.warn("[selftest] Buch {}: {} Zeilen ausserhalb der Seite", id, bad);
            }
        });
        // Ostraka: jede Witz-Scherbe laesst sich wie ein Manuskript an Pult, Presse und Uebersetzungstisch bearbeiten
        then(0, () -> {
            int sheets = 0;
            for (int i = 0; i < de.scribery.Manuscripts.ostraka().size(); i++) {
                Workbench w = new Workbench(de.scribery.Manuscripts.OSTRAKA_BASE + i);
                sheets += w.press.sheets().size();
            }
            LOG.info("[selftest] Ostraka: {} Scherben, {} Boegen", de.scribery.Manuscripts.ostraka().size(), sheets);
        });
        then(0, () -> mc.setScreen(new SheetViewScreen(
                de.scribery.Manuscripts.ostraka().get(2).words().stream().map(w -> w.greek()).toList(), de.scribery.LecternBlockEntity.OSTRAKON_LOOK)));
        then(20, () -> LOG.info("[selftest] Ostrakon-Ansicht offen: {}", mc.screen == null ? "nichts" : mc.screen.getClass().getSimpleName()));
        shot(mc, "35-ostrakon-view");
        then(0, () -> mc.setScreen(new SheetViewScreen(
                de.scribery.Manuscripts.ostraka().get(14).words().stream().map(w -> w.greek()).toList(), de.scribery.LecternBlockEntity.OSTRAKON_LOOK)));
        then(20, () -> { });
        shot(mc, "36-ostrakon-view-small");
        then(0, () -> mc.setScreen(new BookScreen("scribes_handbook", BookText.read("scribes_handbook"))));
        shot(mc, "40-handbook-cover");
        then(0, () -> ((BookScreen) mc.screen).goTo(6));
        shot(mc, "41-handbook-workshop");
        then(0, () -> ((BookScreen) mc.screen).goTo(10));
        shot(mc, "42-handbook-translating");
        then(0, () -> mc.setScreen(new BookScreen("greek_grammar_book", BookText.read("greek_grammar_book"))));
        then(0, () -> ((BookScreen) mc.screen).goTo(8));
        shot(mc, "33-grammar-page-9");
        then(0, () -> mc.setScreen(new BookScreen("greek_forms_grammar_lexicon", BookText.read("greek_forms_grammar_lexicon"))));
        then(0, () -> ((BookScreen) mc.screen).goTo(8));
        shot(mc, "34-forms-page-9");
        then(0, () -> mc.setScreen(new BookScreen("greek_alphabet_primer", BookText.read("greek_alphabet_primer"))));
        shot(mc, "19-book-cover");
        then(0, () -> {
            BookScreen b = (BookScreen) mc.screen;
            LOG.info("[selftest] Buch: {} Seiten", b.pageCount());
            String[] names = { "Alpha", "Beta", "Gamma", "Delta", "Epsilon", "Zeta", "Eta", "Theta", "Iota", "Kappa", "Lambda", "Mu",
                    "Nu", "Xi", "Omicron", "Pi", "Rho", "Sigma", "Tau", "Upsilon", "Phi", "Chi", "Psi", "Omega" };
            StringBuilder spill = new StringBuilder();
            for (int i = 0; i + 1 < names.length; i++) {
                int a0 = b.findPage((i + 1) + ". " + names[i]), a1 = b.findPage((i + 2) + ". " + names[i + 1]);
                if (a1 - a0 != 2) spill.append(names[i]).append('=').append(a1 - a0).append(' ');
            }
            LOG.info("[selftest] Buchstaben, die nicht genau eine Doppelseite haben: {}", spill.length() == 0 ? "keine" : spill);
            b.goTo(b.findPage("1. Alpha"));
        });
        shot(mc, "20-book-letters");
        then(0, () -> ((BookScreen) mc.screen).findPage("20. Upsilon"));
        shot(mc, "21-book-table");

        // Fragment-Varianten (custom_model_data 0 bis 4) und die Fundbloecke als Item gross gezeichnet
        then(0, () -> mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal("preview")) {
            @Override
            public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
                g.fill(0, 0, width, height, 0xFF3A3640);
                int x = 20;
                for (int i = 0; i <= 4; i++) {
                    var st = de.scribery.ManuscriptFragmentItem.of("P1");
                    if (i > 0) st.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                            new net.minecraft.world.item.component.CustomModelData(i));
                    g.pose().pushPose();
                    g.pose().translate(x, 40, 0);
                    g.pose().scale(6, 6, 1);
                    g.renderItem(st, 0, 0);
                    g.pose().popPose();
                    x += 100;
                }
                // Fundbloecke: Sand, Schlamm, Asche, Eis mit Fragment, Scherbenhaufen, Amphore
                var blocks = java.util.List.of(de.scribery.ModBlocks.SUSPICIOUS_SAND, de.scribery.ModBlocks.SUSPICIOUS_MUD,
                        de.scribery.ModBlocks.SUSPICIOUS_ASHES, de.scribery.ModBlocks.FROZEN_FRAGMENT_BLOCK,
                        de.scribery.ModBlocks.SHARD_PILE, de.scribery.ModBlocks.AMPHORA);
                int bx = 20;
                for (var b : blocks) {
                    g.pose().pushPose();
                    g.pose().translate(bx, 170, 0);
                    g.pose().scale(5, 5, 1);
                    g.renderItem(new net.minecraft.world.item.ItemStack(b.get()), 0, 0);
                    g.pose().popPose();
                    bx += 85;
                }
            }
        }));
        shot(mc, "22-variants");

        // Kapitel-Tabs wie im Creative-Menue: Icon, Geschichte und Versbereich (eine Liste, damit sie ins Fenster passt)
        then(0, () -> mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal("tabs")) {
            @Override
            public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
                g.fill(0, 0, width, height, 0xFF3A3640);
                float s = Math.min(1f, (height - 6) / (21f * 11f));
                g.pose().pushPose();
                g.pose().scale(s, s, 1);
                for (int c = 1; c <= 21; c++) {
                    var info = de.scribery.Chapters.of(c);
                    int y = 3 + (c - 1) * 11;
                    var icon = net.minecraft.core.registries.BuiltInRegistries.ITEM.get(
                            net.minecraft.resources.ResourceLocation.parse(info.icon()));
                    g.pose().pushPose();
                    g.pose().translate(8, y, 0);
                    g.pose().scale(0.65f, 0.65f, 1);
                    g.renderItem(new net.minecraft.world.item.ItemStack(icon), 0, 0);
                    g.pose().popPose();
                    g.drawString(font, info.title() + " · John " + info.range(), 24, y + 1, 0xFFFFFFFF);
                }
                g.pose().popPose();
            }
        }));
        shot(mc, "23-chapter-tabs");

        // Nahansicht: dasselbe Fragment in allen Zustaenden (normal, verkohlt, wasser, verblasst, gefroren) wie auf dem Pult
        then(0, () -> mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal("closeups")) {
            @Override
            public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
                g.fill(0, 0, width, height, 0xFF3A3640);
                var ui = UiLayout.get();
                int[] f = ui.rect("fragment");
                var words = de.scribery.Manuscripts.load().get(5).words().stream().map(w -> w.greek()).toList();
                float s = Math.min(2f, (width - 10) / (5f * (f[2] + 6)));
                String[] names = { "normal", "charred", "water", "faded", "frozen" };
                for (int look = 0; look < 5; look++) {
                    g.pose().pushPose();
                    g.pose().translate(5 + look * (f[2] + 6) * s, (height - f[3] * s) / 2f, 0);
                    g.pose().scale(s, s, 1f);
                    var fit = FragmentLayout.fit(font, words, new int[] { 0, 0, f[2], f[3] });
                    RaggedPaper.draw(g, ui, fit.paper()[0], fit.paper()[1], fit.paper()[2], fit.paper()[3], 2, look);
                    for (int i = 0; i < fit.words().length; i++) {
                        g.drawString(font, words.get(i), fit.words()[i][0], fit.words()[i][1], RaggedPaper.ink(ui, look), false);
                    }
                    g.drawString(font, names[look], 2, f[3] + 4, 0xFFFFFFFF, false);
                    g.pose().popPose();
                }
            }
        }));
        shot(mc, "24-fragment-closeups");

        // Die Amphoren-Varianten als Item (liegende Varianten zeigen im Item die stehende Form; gedreht wird erst im Blockstate)
        then(0, () -> mc.setScreen(new net.minecraft.client.gui.screens.Screen(net.minecraft.network.chat.Component.literal("amphorae")) {
            @Override
            public void render(net.minecraft.client.gui.GuiGraphics g, int mx, int my, float pt) {
                g.fill(0, 0, width, height, 0xFF3A3640);
                var all = new java.util.ArrayList<de.scribery.Reg.Entry<net.minecraft.world.level.block.Block>>();
                all.add(de.scribery.ModBlocks.AMPHORA);
                all.addAll(de.scribery.ModBlocks.AMPHORA_VARIANTS);
                float s = Math.min(6f, (width - 10) / (all.size() * 20f));
                for (int i = 0; i < all.size(); i++) {
                    g.pose().pushPose();
                    g.pose().translate(5 + i * 20 * s, height / 2f - 8 * s, 0);
                    g.pose().scale(s, s, 1);
                    g.renderItem(new net.minecraft.world.item.ItemStack(all.get(i).get()), 0, 0);
                    g.pose().popPose();
                }
            }
        }));
        shot(mc, "25-amphora-variants");

        // Das Manuscript Archive mit Beispieldaten: vorn vollstaendig, dann lueckenhaft, dann fast leer
        then(0, () -> {
            var real = de.scribery.Manuscripts.load();
            var data = de.scribery.ArchiveData.EMPTY;
            for (int i = 0; i < real.size(); i++) {
                de.scribery.core.ArchiveProgress p = de.scribery.core.ArchiveProgress.NONE;
                // Vorn viel, aber mit Luecken in jeder Bahn an anderer Stelle: Urtext fehlt bei jedem elften Manuskript,
                // der Druck nur fuer die ersten 30 und dann jedes dritte, die Uebersetzung nur bei einigen Bloecken
                if (i < 80) {
                    boolean found = i % 11 != 4;
                    long printed = i < 30 ? Long.MAX_VALUE : (i % 3 == 0 ? Long.MAX_VALUE : 0L);
                    long translated = (i < 12 || (i >= 20 && i < 26)) ? Long.MAX_VALUE : 0L;
                    p = new de.scribery.core.ArchiveProgress(found, printed, translated);
                } else if (i >= 300 && i < 330) {
                    p = new de.scribery.core.ArchiveProgress(true, Long.MAX_VALUE, Long.MAX_VALUE);
                } else if (i % 17 == 0) {
                    p = de.scribery.core.ArchiveProgress.NONE.withFound();
                }
                if (!p.isEmpty()) data = data.with(real.get(i).id(), p);
            }
            ClientArchive.set(data, java.util.List.of());
            mc.setScreen(new ArchiveScreen(null));
        });
        shot(mc, "26-archive-top");
        then(0, () -> ((ArchiveScreen) mc.screen).debugScrollBy(300));
        shot(mc, "27-archive-gaps");
        then(0, () -> ((ArchiveScreen) mc.screen).debugJumpToChapter(4));
        shot(mc, "28-archive-chapter-4");
        then(0, () -> ((ArchiveScreen) mc.screen).debugFoundOnly(true));
        shot(mc, "28b-archive-found-only");
        then(0, () -> ((ArchiveScreen) mc.screen).debugFoundOnly(false));

        // Buecher mit Querverweisen: Inhaltsverzeichnis, Sprung zu einem Buchstaben, Sprung ins andere Buch, Zurueck
        then(0, () -> mc.setScreen(new BookScreen("greek_alphabet_primer", BookText.read("greek_alphabet_primer"))));
        then(0, () -> {
            BookScreen b = (BookScreen) mc.screen;
            b.goTo(b.findPage("Click a link"));
        });
        shot(mc, "29-book-contents");
        then(0, () -> ((BookScreen) mc.screen).debugFollow("#phi"));
        shot(mc, "30-book-link-alpha");
        then(0, () -> ((BookScreen) mc.screen).debugFollow("book:greek_grammar_book#contents"));
        shot(mc, "31-book-other-book");
        then(0, () -> {
            BookScreen b = (BookScreen) mc.screen;
            LOG.info("[selftest] Buch nach Links: {} Seite {} Verlauf {}", b.debugBook(), b.debugPage(), b.debugHistory());
            if (!"greek_grammar_book".equals(b.debugBook()) || b.debugHistory() != 2) throw new IllegalStateException("Linksprung falsch");
        });
        then(0, () -> mc.setScreen(new BookScreen("complete_greek_lexicon", BookText.read("complete_greek_lexicon"))));
        then(0, () -> ((BookScreen) mc.screen).debugFollow("#kappa"));
        shot(mc, "32-lexicon");

        // Rezeptbilder fuer die Doku (docs/images/recipes), gelesen aus den echten Rezept-Dateien
        recipes(mc);

        then(10, () -> {
            LOG.info("[selftest] fertig");
            mc.stop();
        });
    }

    private static String preview(net.minecraft.util.FormattedCharSequence seq) {
        StringBuilder sb = new StringBuilder();
        seq.accept((idx, st, cp) -> { if (sb.length() < 40) sb.appendCodePoint(cp); return true; });
        return sb.toString();
    }
}
