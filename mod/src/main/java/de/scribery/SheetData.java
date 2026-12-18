package de.scribery;

import java.util.ArrayList;
import java.util.List;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * Inhalt eines bedruckten oder uebersetzten Bogens. Ein Bogen kann mehrere aufeinanderfolgende Seiten eines Fragments
 * tragen: Die Presse teilt lange Fragmente auf, die Ablage fuegt die Teile wieder zu einem Blatt zusammen.
 *
 * @param fragment Index des Platzhalter-Fragments, -1 beim freien Druck
 * @param page     erste Seite (Bogen der Presse) im Fragment, -1 beim freien Druck
 * @param lines    die gedruckten Zeilen (lateinische Umschrift)
 * @param english  die Uebersetzung, ein Eintrag pro Wort; leer bei einem unuebersetzten Bogen
 * @param pages    wie viele Seiten ab {@code page} auf dem Bogen stehen, mindestens 1
 */
public record SheetData(int fragment, int page, List<String> lines, List<String> english, int pages) {
    /** So viele Eintraege (Zeilen bzw. Woerter) darf ein zusammengefuegter Bogen hoechstens haben. */
    public static final int MAX_ENTRIES = 4096;

    public static final Codec<SheetData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("fragment").forGetter(SheetData::fragment),
            Codec.INT.fieldOf("page").forGetter(SheetData::page),
            Codec.STRING.listOf().fieldOf("lines").forGetter(SheetData::lines),
            Codec.STRING.listOf().optionalFieldOf("english", List.of()).forGetter(SheetData::english),
            Codec.INT.optionalFieldOf("pages", 1).forGetter(SheetData::pages)
    ).apply(i, SheetData::new));

    public static final StreamCodec<ByteBuf, SheetData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SheetData::fragment,
            ByteBufCodecs.VAR_INT, SheetData::page,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(MAX_ENTRIES)), SheetData::lines,
            ByteBufCodecs.STRING_UTF8.apply(ByteBufCodecs.list(MAX_ENTRIES)), SheetData::english,
            ByteBufCodecs.VAR_INT, SheetData::pages,
            SheetData::new);

    public SheetData {
        pages = Math.max(1, pages);
    }

    /** Ein Bogen mit genau einer Seite. */
    public SheetData(int fragment, int page, List<String> lines, List<String> english) {
        this(fragment, page, lines, english, 1);
    }

    /** Nur ein Bogen mit Fragment-Bezug laesst sich uebersetzen. */
    public boolean translatable() {
        return fragment >= 0 && page >= 0 && english.isEmpty();
    }

    /** Letzte Seite auf dem Bogen. */
    public int lastPage() {
        return page + pages - 1;
    }

    /**
     * Fuegt zwei Boegen desselben Fragments zusammen, wenn sie aneinander anschliessen (in beliebiger Reihenfolge) und
     * beide gedruckt bzw. beide uebersetzt sind; sonst null. Freie Drucke werden nie zusammengefuegt.
     */
    public static SheetData merge(SheetData a, SheetData b) {
        if (a == null || b == null || a.fragment < 0 || a.fragment != b.fragment || a.page < 0 || b.page < 0) return null;
        if (a.english.isEmpty() != b.english.isEmpty()) return null;
        if (b.lastPage() + 1 == a.page) {
            SheetData t = a;
            a = b;
            b = t;
        }
        if (a.lastPage() + 1 != b.page) return null;
        if (a.lines.size() + b.lines.size() > MAX_ENTRIES || a.english.size() + b.english.size() > MAX_ENTRIES) return null;
        List<String> lines = new ArrayList<>(a.lines);
        lines.addAll(b.lines);
        List<String> english = new ArrayList<>(a.english);
        english.addAll(b.english);
        return new SheetData(a.fragment, a.page, List.copyOf(lines), List.copyOf(english), a.pages + b.pages);
    }
}
