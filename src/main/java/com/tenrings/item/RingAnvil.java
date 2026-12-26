package com.tenrings.item;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AnvilMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.AnvilUpdateEvent;
import net.minecraftforge.event.entity.player.AnvilRepairEvent;

/** Anvil: rings + rings = one set with all of them. It is free, and the anvil doesn't get damaged. */
public final class RingAnvil {
    private RingAnvil() {}

    private static final int RESULT = 2;

    public static void register() {
        AnvilUpdateEvent.BUS.addListener(RingAnvil::onAnvil);
        AnvilRepairEvent.BUS.addListener(RingAnvil::onTaken);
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
        event.setCost(0);
        event.setMaterialCost(1);
        if (event.getPlayer() != null && event.getPlayer().containerMenu instanceof AnvilMenu menu && !(menu.slots.get(RESULT) instanceof FreeSlot)) {
            menu.slots.set(RESULT, new FreeSlot(menu, menu.slots.get(RESULT)));
        }
    }

    private static void onTaken(AnvilRepairEvent event) {
        if (RingsItem.rings(event.getOutput()) != 0 && RingsItem.rings(event.getRight()) != 0) event.setBreakChance(0.0F);
    }

    /** Minecraft doesn't let you take anything out of an anvil that costs 0 levels. This slot does, but only for rings. */
    private static final class FreeSlot extends Slot {
        private final AnvilMenu menu;
        private final Slot normal;

        FreeSlot(AnvilMenu menu, Slot normal) {
            super(normal.container, normal.getContainerSlot(), normal.x, normal.y);
            this.menu = menu;
            this.normal = normal;
            this.index = normal.index;
        }

        @Override
        public boolean mayPlace(ItemStack stack) { return false; }

        @Override
        public boolean mayPickup(Player player) {
            return this.menu.getCost() == 0 && RingsItem.rings(this.getItem()) != 0 || this.normal.mayPickup(player);
        }

        @Override
        public void onTake(Player player, ItemStack stack) { this.normal.onTake(player, stack); }
    }
}
