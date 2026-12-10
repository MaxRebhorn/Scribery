package de.scribery;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.inventory.MenuType;

public final class ModMenus {
    public static final Reg.Registrar<MenuType<?>> MENUS = Reg.create(Registries.MENU);

    public static final Reg.Entry<MenuType<MintMenu>> MINT =
            MENUS.register("minting_table", () -> new MenuType<>(MintMenu::new, FeatureFlags.DEFAULT_FLAGS));

    public static final Reg.Entry<MenuType<ScribeAskMenu>> ASK =
            MENUS.register("scribe_ask", () -> new MenuType<>(ScribeAskMenu::new, FeatureFlags.DEFAULT_FLAGS));

    /** Erzwingt das Laden der Klasse (die Registrierung geschieht beim Laden). */
    public static void init() {}

    private ModMenus() {}
}
