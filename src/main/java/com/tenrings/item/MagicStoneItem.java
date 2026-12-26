package com.tenrings.item;

import com.tenrings.power.RingPower;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.function.Consumer;

/** A Magic Stone. You find it in its Ring Shrine, and it goes into the middle of the recipe of a ring. */
public class MagicStoneItem extends Item {
    private final RingPower power;

    public MagicStoneItem(RingPower power, Item.Properties properties) {
        super(properties);
        this.power = power;
    }

    /** There is only one in the whole world, so it never disappears when it lies on the ground. */
    @Override
    public int getEntityLifespan(ItemStack stack, Level level) { return Integer.MAX_VALUE; }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("power.tenrings." + this.power.id() + ".info").withStyle(s -> s.withColor(RingPower.color(this.power.ordinal()))));
        tooltip.accept(Component.translatable("tooltip.tenrings.stone").withStyle(s -> s.withColor(0xAAAAAA)));
        tooltip.accept(Component.translatable("tooltip.tenrings.found").withStyle(s -> s.withColor(0x777777)));
    }
}
