package de.scribery;

import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.registries.Registries;

public final class ModComponents {
    public static final Reg.Registrar<DataComponentType<?>> COMPONENTS = Reg.create(Registries.DATA_COMPONENT_TYPE);

    public static final Reg.Entry<DataComponentType<SheetData>> SHEET =
            COMPONENTS.registerComponentType("sheet", b -> b.persistent(SheetData.CODEC).networkSynchronized(SheetData.STREAM_CODEC));

    /** Welches Manuskript ein Fragment-Item zeigt: die ID wie "P7". */
    public static final Reg.Entry<DataComponentType<String>> MANUSCRIPT =
            COMPONENTS.registerComponentType("manuscript",
                    b -> b.persistent(com.mojang.serialization.Codec.STRING)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8));

    /** Welcher Witz auf einem Ostrakon steht (ID aus ostraka-jokes.json). */
    public static final Reg.Entry<DataComponentType<String>> JOKE =
            COMPONENTS.registerComponentType("joke",
                    b -> b.persistent(com.mojang.serialization.Codec.STRING)
                            .networkSynchronized(net.minecraft.network.codec.ByteBufCodecs.STRING_UTF8));

    /** Erzwingt das Laden der Klasse (die Registrierung geschieht beim Laden). */
    public static void init() {}

    private ModComponents() {}
}
