package de.scribery;

import java.util.ArrayList;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.function.UnaryOperator;

import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;

/**
 * Eigene, loaderunabhaengige Registrierung. Der Mod legt hier alle Bloecke, Items usw. an; die Lader-Schicht (NeoForge:
 * RegisterEvent, Fabric: Registry.register beim Start) uebertraegt sie danach in die echten Registries. Jeder Eintrag wird beim
 * ersten {@code get()} erzeugt und danach wiederverwendet, die Reihenfolge der Registrierung spielt also keine Rolle.
 */
public final class Reg {
    private static final List<Registrar<?>> ALL = new ArrayList<>();

    private Reg() {}

    public static <T> Registrar<T> create(ResourceKey<? extends Registry<T>> key) {
        Registrar<T> r = new Registrar<>(key);
        ALL.add(r);
        return r;
    }

    /** Die Items haben eigene Hilfen (wie bei NeoForge: registerItem, registerSimpleItem, registerSimpleBlockItem). */
    public static ItemRegistrar items() {
        ItemRegistrar r = new ItemRegistrar();
        ALL.add(r);
        return r;
    }

    /** Alle Registries, fuer die der Mod etwas anlegt, in der Reihenfolge des Anlegens (ohne Doppelte). */
    public static List<ResourceKey<? extends Registry<?>>> keys() {
        List<ResourceKey<? extends Registry<?>>> out = new ArrayList<>();
        for (Registrar<?> r : ALL) if (!out.contains(r.key)) out.add(r.key);
        return out;
    }

    /** Gibt jeden Eintrag der Registry {@code key} an {@code sink} (Id, Wert). */
    public static void forEach(ResourceKey<? extends Registry<?>> key, BiConsumer<ResourceLocation, Object> sink) {
        for (Registrar<?> r : ALL) {
            if (!r.key.equals(key)) continue;
            for (Entry<?> e : r.entries) sink.accept(e.id, e.get());
        }
    }

    public static class Registrar<T> {
        final ResourceKey<? extends Registry<T>> key;
        final List<Entry<? extends T>> entries = new ArrayList<>();

        Registrar(ResourceKey<? extends Registry<T>> key) {
            this.key = key;
        }

        public <I extends T> Entry<I> register(String name, Supplier<? extends I> factory) {
            Entry<I> e = new Entry<>(ResourceLocation.fromNamespaceAndPath(Scribery.MODID, name), factory);
            entries.add(e);
            return e;
        }

        /** Datenkomponenten: {@code registerComponentType("sheet", b -> b.persistent(...))}. */
        @SuppressWarnings({"unchecked", "rawtypes"})
        public <V> Entry<DataComponentType<V>> registerComponentType(String name, UnaryOperator<DataComponentType.Builder<V>> builder) {
            Registrar<DataComponentType<?>> self = (Registrar<DataComponentType<?>>) (Registrar) this;
            return (Entry<DataComponentType<V>>) (Entry<?>) self.<DataComponentType<?>>register(name,
                    () -> builder.apply(DataComponentType.<V>builder()).build());
        }
    }

    public static final class ItemRegistrar extends Registrar<Item> {
        ItemRegistrar() {
            super(net.minecraft.core.registries.Registries.ITEM);
        }

        public Entry<Item> registerItem(String name, Function<Item.Properties, ? extends Item> factory) {
            return register(name, () -> factory.apply(new Item.Properties()));
        }

        public Entry<Item> registerSimpleItem(String name) {
            return registerItem(name, Item::new);
        }

        public Entry<Item> registerSimpleBlockItem(String name, Supplier<? extends Block> block, Item.Properties props) {
            return register(name, () -> new BlockItem(block.get(), props));
        }
    }

    /** Ein registrierter Eintrag; entspricht dem Holder bei NeoForge (get, getId). */
    public static final class Entry<I> implements Supplier<I> {
        private final ResourceLocation id;
        private Supplier<? extends I> factory;
        private I value;

        Entry(ResourceLocation id, Supplier<? extends I> factory) {
            this.id = id;
            this.factory = factory;
        }

        @Override
        public I get() {
            if (value == null) {
                value = factory.get();
                factory = null;
            }
            return value;
        }

        public ResourceLocation getId() {
            return id;
        }
    }
}
