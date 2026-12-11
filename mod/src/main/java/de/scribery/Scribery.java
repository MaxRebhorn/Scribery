package de.scribery;

/**
 * Gemeinsamer Teil des Mods. Der Lader (NeoForge oder Fabric, siehe die Module mod und fabric) setzt zuerst
 * {@link Platform#set}, ruft dann {@link #init()} und uebertraegt danach alles aus {@link Reg} in die Registries.
 */
public final class Scribery {
    public static final String MODID = "scribery";

    private Scribery() {}

    /** Legt alle Bloecke, Items usw. an (jede Klasse registriert sich beim Laden in {@link Reg}). */
    public static void init() {
        ModBlocks.init();
        ModBlockEntities.init();
        ModAttachments.init();
        ModRules.init();
        ModComponents.init();
        ModItems.init();
        ModPotions.init();
        ModLoot.init();
        ModRecipes.init();
        ModMenus.init();
        ModStructures.init();
        ModFeatures.init();
        ModVillagers.init();
    }
}
