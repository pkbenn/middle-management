package com.middlemanagement.upkeep;

import com.middlemanagement.MiddleManagement;
import com.middlemanagement.registry.ModItems;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.Unbreakable;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.AnvilUpdateEvent;

/**
 * Tenure Goop: the very expensive Goop. The Synthesizer makes it from Level 9 for 25,000 Goop. Put a tool, weapon or
 * armor piece in an anvil with one Tenure Goop and it becomes unbreakable for good. "Once tenured, an item can never be
 * let go."
 */
@EventBusSubscriber(modid = MiddleManagement.MODID)
public final class TenureGoop {
    private TenureGoop() {}

    /** {@code left} made unbreakable (and fully repaired), or empty if Tenure Goop can't go on it. */
    public static ItemStack tenured(ItemStack left) {
        if (!left.isDamageableItem() || left.has(DataComponents.UNBREAKABLE)) return ItemStack.EMPTY;
        ItemStack out = left.copy();
        out.setDamageValue(0);
        out.set(DataComponents.UNBREAKABLE, new Unbreakable(true));
        return out;
    }

    @SubscribeEvent
    static void onAnvil(AnvilUpdateEvent event) {
        if (!event.getRight().is(ModItems.TENURE_GOOP.get())) return;
        ItemStack out = tenured(event.getLeft());
        if (out.isEmpty()) return;
        if (event.getName() != null && !event.getName().isBlank()) {
            out.set(DataComponents.CUSTOM_NAME, net.minecraft.network.chat.Component.literal(event.getName()));
        }
        event.setOutput(out);
        event.setCost(1);
        event.setMaterialCost(1);
    }
}
