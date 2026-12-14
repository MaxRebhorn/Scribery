package de.scribery;

import java.util.List;
import java.util.function.Supplier;

import com.mojang.datafixers.util.Pair;
import com.mojang.serialization.Codec;

import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.levelgen.structure.pools.StructurePoolElement;
import net.minecraft.world.level.levelgen.structure.pools.StructureTemplatePool;

/**
 * Was sich zwischen NeoForge und Fabric unterscheidet. Der Mod selbst kennt nur diese Schnittstelle; der Lader
 * setzt beim Start seine Umsetzung ({@link #set}), noch bevor eine der Mod-Klassen benutzt wird.
 */
public interface Platform {
    /** Gespeicherte Spielerdaten (bei NeoForge ein Attachment, bei Fabric ein Data Attachment); bleiben nach dem Tod erhalten. */
    interface PlayerData<T> {
        T get(Player player);

        void set(Player player, T value);
    }

    <T> PlayerData<T> playerData(String name, Supplier<T> initial, Codec<T> codec);

    /** Eine Spielregel (/gamerule) anmelden, die wahr oder falsch ist. */
    net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.BooleanValue> booleanRule(String name, boolean initial);

    /** Eine Spielregel (/gamerule) anmelden, die eine Zahl ab 0 ist. */
    net.minecraft.world.level.GameRules.Key<net.minecraft.world.level.GameRules.IntegerValue> intRule(String name, int initial);

    /** Vom Client zum Server schicken (nur auf dem Client aufrufen). */
    void sendToServer(CustomPacketPayload payload);

    /** Vom Server zu einem Spieler schicken. */
    void sendToPlayer(ServerPlayer player, CustomPacketPayload payload);

    /** Zugriff auf die privaten Listen eines Struktur-Pools (siehe VillageInjection). */
    PoolAccess poolAccess(StructureTemplatePool pool);

    interface PoolAccess {
        List<Pair<StructurePoolElement, Integer>> rawTemplates();

        void setRawTemplates(List<Pair<StructurePoolElement, Integer>> raw);

        ObjectArrayList<StructurePoolElement> templates();
    }

    /** Brenndauer eines Items im Ofen in Ticks (0 = kein Brennstoff). */
    int burnTime(ItemStack stack);

    /** Was nach dem Verbrennen uebrig bleibt (Lavaeimer: Eimer); leer, wenn nichts. */
    ItemStack remainder(ItemStack stack);

    /** Ein Creative-Tab-Builder, dessen Position der Lader selbst vergibt. */
    CreativeModeTab.Builder tabBuilder();

    /** Haelt die Umsetzung des Laders. */
    Holder HOLDER = new Holder();

    final class Holder {
        private Platform platform;

        private Holder() {}
    }

    static void set(Platform platform) {
        HOLDER.platform = platform;
    }

    static Platform get() {
        Platform p = HOLDER.platform;
        if (p == null) throw new IllegalStateException("Platform not set: the loader entry point must call Platform.set first");
        return p;
    }
}
