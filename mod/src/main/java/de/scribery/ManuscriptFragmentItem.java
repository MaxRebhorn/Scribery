package de.scribery;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;

/** Ein Manuskriptfragment. Welches, steht im Datenfeld {@link ModComponents#MANUSCRIPT} (die ID, z. B. "P7"). */
public class ManuscriptFragmentItem extends Item {
    public ManuscriptFragmentItem(Properties props) {
        super(props.stacksTo(1));
    }

    /** Ein Fragment im normalen Zustand. */
    public static ItemStack of(String id) {
        return of(id, 0);
    }

    /** Ein Fragment mit Zustand {@code look} (siehe {@link #variant}); den Zustand bestimmt der Fundort, siehe FindPools.variantFor. */
    public static ItemStack of(String id, int look) {
        ItemStack s = new ItemStack(ModItems.MANUSCRIPT_FRAGMENT.get());
        s.set(ModComponents.MANUSCRIPT.get(), id);
        if (look > 0) s.set(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA,
                new net.minecraft.world.item.component.CustomModelData(look));
        return s;
    }

    /** Zustand des Fragments: der Wert von custom_model_data (0 normal, 1 verkohlt, 2 wasser, 3 verblasst, 4 gefroren). */
    public static int variant(ItemStack stack) {
        var cmd = stack.get(net.minecraft.core.component.DataComponents.CUSTOM_MODEL_DATA);
        return cmd == null ? 0 : cmd.value();
    }

    /** Index des Manuskripts in {@link Manuscripts}, oder -1, wenn das Item keins (mehr) kennt. */
    public static int indexOf(ItemStack stack) {
        String id = stack.get(ModComponents.MANUSCRIPT.get());
        return id == null ? -1 : Manuscripts.indexOf(id);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int index = indexOf(stack);
        if (index < 0) return InteractionResultHolder.pass(stack);
        if (level.isClientSide) de.scribery.client.ClientHooks.openFragmentView(index, variant(stack));
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Wer das Fragment bei sich traegt, hat es gefunden (FoundLog); die Uhr fuer den Verfall laeuft erst, wenn er es weglegt. */
    @Override
    public void inventoryTick(ItemStack stack, Level level, net.minecraft.world.entity.Entity entity, int slot, boolean selected) {
        if (level.isClientSide || !(entity instanceof net.minecraft.server.level.ServerPlayer player)) return;
        String id = stack.get(ModComponents.MANUSCRIPT.get());
        if (id != null && id.indexOf('+') < 0) FoundLog.touch(player, id);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext ctx, List<Component> tip, TooltipFlag flag) {
        // Bewusst keine Versangabe: Welche Stelle es ist, soll man selbst herausfinden.
        String id = stack.get(ModComponents.MANUSCRIPT.get());
        if (id == null) return;
        if (id.indexOf('+') >= 0) {
            tip.add(Component.literal("Stitched: " + id.replace("+", " + ")).withStyle(net.minecraft.ChatFormatting.GRAY));
            return;
        }
        int tier = FindPools.tier(id);
        if (tier < 1 || tier > 3) return;
        ChatFormatting color = switch (tier) { case 1 -> ChatFormatting.GREEN; case 2 -> ChatFormatting.YELLOW; default -> ChatFormatting.RED; };
        String name = switch (tier) { case 1 -> "easy"; case 2 -> "medium"; default -> "hard"; };
        tip.add(Component.translatable("tooltip.scribery.difficulty",
                Component.translatable("tooltip.scribery.difficulty." + name).withStyle(color)).withStyle(ChatFormatting.GRAY));
    }
}
