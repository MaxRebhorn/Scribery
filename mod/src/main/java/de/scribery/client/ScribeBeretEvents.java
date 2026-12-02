package de.scribery.client;

import net.minecraft.client.model.geom.EntityModelSet;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.VillagerRenderer;

/** Meldet Modell und Layer des Scribe-Baretts an (der Lader ruft das auf). */
public final class ScribeBeretEvents {
    private ScribeBeretEvents() {}

    /** Das Barett fuer den Villager-Renderer; fuer andere Renderer null. Den Layer haengt der Lader an. */
    public static ScribeBeretLayer layerFor(EntityRenderer<?> renderer, EntityModelSet models) {
        return renderer instanceof VillagerRenderer villagerRenderer ? new ScribeBeretLayer(villagerRenderer, models) : null;
    }
}
