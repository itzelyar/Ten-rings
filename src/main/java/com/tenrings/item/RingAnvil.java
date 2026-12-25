package com.tenrings.item;

import com.tenrings.Config;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AnvilUpdateEvent;

/** Anvil: rings + rings = one set with all of them. */
public final class RingAnvil {
    private RingAnvil() {}

    public static void register() {
        AnvilUpdateEvent.BUS.addListener(RingAnvil::onAnvil);
    }

    private static void onAnvil(AnvilUpdateEvent event) {
        ItemStack left = event.getLeft(), right = event.getRight();
        int a = RingsItem.rings(left), b = RingsItem.rings(right);
        if (a == 0 || b == 0 || (a & b) != 0) return; // the same ring twice: no result, so nothing gets lost
        ItemStack out = RingsItem.set(a | b, RingsItem.selected(left));
        String name = event.getName();
        if (name != null && !name.isBlank() && !name.equals(left.getHoverName().getString())) out.set(DataComponents.CUSTOM_NAME, Component.literal(name));
        else if (left.get(DataComponents.CUSTOM_NAME) != null) out.set(DataComponents.CUSTOM_NAME, left.get(DataComponents.CUSTOM_NAME));
        event.setOutput(out);
        event.setCost(Config.ANVIL_COST.get());
        event.setMaterialCost(1);
    }
}
