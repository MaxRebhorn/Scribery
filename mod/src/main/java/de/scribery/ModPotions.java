package de.scribery;

import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.item.alchemy.Potion;
import net.minecraft.world.item.alchemy.PotionBrewing;
import net.minecraft.world.item.alchemy.Potions;

/**
 * Der Form-Finder-Trank: Wasserflasche und Papyrusfetzen im Braustand. Wer ihn trinkt, sieht an den Stationen die Form
 * eines Wortes (nicht seine Bedeutung), siehe docs/DESIGN-FORM-FINDER.md.
 */
public final class ModPotions {
    /** 3 Minuten. */
    private static final int DURATION = 3 * 60 * 20;

    public static final Reg.Registrar<MobEffect> EFFECTS = Reg.create(Registries.MOB_EFFECT);
    public static final Reg.Registrar<Potion> POTIONS = Reg.create(Registries.POTION);

    public static final Reg.Entry<MobEffect> FORM_SIGHT = EFFECTS.register("form_sight",
            () -> new MobEffect(MobEffectCategory.BENEFICIAL, 0xC4944A) {});
    public static final Reg.Entry<Potion> FORM_FINDER = POTIONS.register("form_finder",
            () -> new Potion("form_finder", new MobEffectInstance(formSight(), DURATION)));

    public static Holder<MobEffect> formSight() {
        return BuiltInRegistries.MOB_EFFECT.wrapAsHolder(FORM_SIGHT.get());
    }

    /** Vom Lader in das Brauregister eingetragen. */
    public static void addBrewing(PotionBrewing.Builder builder) {
        builder.addMix(Potions.WATER, ModItems.PAPYRUS_SCRAP.get(), BuiltInRegistries.POTION.wrapAsHolder(FORM_FINDER.get()));
    }

    /** Erzwingt das Laden der Klasse. */
    public static void init() {}

    private ModPotions() {}
}
