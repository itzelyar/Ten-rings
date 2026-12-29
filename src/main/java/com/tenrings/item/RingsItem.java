package com.tenrings.item;

import com.tenrings.TenRings;
import com.tenrings.power.Cooldowns;
import com.tenrings.power.RingPower;
import com.tenrings.power.Powers;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.CustomModelData;
import net.minecraft.world.item.component.TooltipDisplay;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * One ring, or a set of rings. Right-click uses the chosen power, Ctrl + scroll chooses another one, left-click throws all of them.
 * A set remembers its rings in its data: "Rings" has one bit for each ring, "Selected" is the number of the chosen power.
 */
public class RingsItem extends Item {
    private final RingPower single; // null = a set

    public RingsItem(RingPower single, Item.Properties properties) {
        super(properties);
        this.single = single;
    }

    // ------------------------------------------------------------------ what is inside

    private static CompoundTag data(ItemStack stack) {
        return stack.getOrDefault(DataComponents.CUSTOM_DATA, CustomData.EMPTY).copyTag();
    }

    /** One bit for each ring, 0 = these are no rings. */
    public static int rings(ItemStack stack) {
        if (!(stack.getItem() instanceof RingsItem item)) return 0;
        return item.single != null ? item.single.bit() : data(stack).getIntOr("Rings", RingPower.ALL) & RingPower.ALL;
    }

    public static int count(int rings) { return Integer.bitCount(rings); }

    /** The rings a player holds: main hand first, then the other hand. */
    public static ItemStack held(Player player) {
        if (player.getMainHandItem().getItem() instanceof RingsItem) return player.getMainHandItem();
        if (player.getOffhandItem().getItem() instanceof RingsItem) return player.getOffhandItem();
        return ItemStack.EMPTY;
    }

    /** A set with these rings. */
    static ItemStack set(int rings, int selected) {
        ItemStack stack = new ItemStack(TenRings.RING_SET.get());
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> {
            tag.putInt("Rings", rings);
            tag.putInt("Selected", selected);
        });
        updatePicture(stack);
        return stack;
    }

    /** For the picture (items/rings.json): which rings are missing, and the chosen one, because that is the one you see in your hand. */
    public static void updatePicture(ItemStack stack) {
        if (!(stack.getItem() instanceof RingsItem item) || item.single != null) return;
        String chosen = RingPower.id(selected(stack));
        CustomModelData old = stack.get(DataComponents.CUSTOM_MODEL_DATA);
        if (old != null && old.strings().equals(List.of(chosen))) return;
        int rings = rings(stack);
        List<Boolean> missing = new ArrayList<>();
        for (RingPower power : RingPower.values()) missing.add((rings & power.bit()) == 0);
        stack.set(DataComponents.CUSTOM_MODEL_DATA, new CustomModelData(List.of(), missing, List.of(chosen), List.of()));
    }

    // ------------------------------------------------------------------ choosing a power

    /** All powers of this set, in order. With ten rings also number 10. */
    public static List<Integer> powers(ItemStack stack) {
        int rings = rings(stack);
        List<Integer> list = new ArrayList<>();
        for (int i = 0; i < RingPower.COUNT; i++) {
            if ((rings & 1 << i) != 0) list.add(i);
        }
        if (rings == RingPower.ALL) list.add(RingPower.ULTIMATE);
        return list;
    }

    public static int selected(ItemStack stack) {
        List<Integer> powers = powers(stack);
        int selected = data(stack).getIntOr("Selected", -1);
        return powers.contains(selected) || powers.isEmpty() ? Math.max(0, selected) : powers.get(0);
    }

    public static void select(ItemStack stack, int index) {
        if (!powers(stack).contains(index)) return;
        CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putInt("Selected", index));
        updatePicture(stack);
    }

    /** The next (1) or the one before (-1). */
    public static int next(ItemStack stack, int from, int direction) {
        List<Integer> powers = powers(stack);
        if (powers.isEmpty()) return 0;
        return powers.get(Math.floorMod(powers.indexOf(from) + direction, powers.size()));
    }

    // ------------------------------------------------------------------ using it

    @Override
    public InteractionResult use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        int power = selected(stack);
        if (Cooldowns.left(player, power) > 0 || !Cooldowns.canUse(player, power, level.isClientSide() ? 0 : 2)) return InteractionResult.FAIL;
        Cooldowns.start(player, power); // on both sides: the client needs it for the bar
        Cooldowns.used(player, power, count(rings(stack)));
        if (player instanceof ServerPlayer server) Powers.use(server, power, count(rings(stack)));
        return InteractionResult.SUCCESS;
    }

    @Override
    public Component getName(ItemStack stack) {
        if (this.single != null) return super.getName(stack);
        int count = count(rings(stack));
        return count == RingPower.COUNT ? Component.translatable("item.tenrings.rings") : Component.translatable("item.tenrings.rings.count", count);
    }

    /** The last player who had these rings, or null. */
    static UUID owner(ItemStack stack) {
        String owner = data(stack).getStringOr("Owner", "");
        try {
            return owner.isEmpty() ? null : UUID.fromString(owner);
        } catch (IllegalArgumentException e) {
            return null;
        }
    }

    /** The rings remember who has them. */
    @Override
    public void inventoryTick(ItemStack stack, ServerLevel level, Entity entity, EquipmentSlot slot) {
        super.inventoryTick(stack, level, entity, slot);
        if (entity instanceof ServerPlayer player && !player.getUUID().equals(owner(stack))) {
            CustomData.update(DataComponents.CUSTOM_DATA, stack, tag -> tag.putString("Owner", player.getUUID().toString()));
        }
    }

    /** They come back to you when they lie on the ground: see RingReturn. */
    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) { return RingReturn.onGround(stack, entity); }

    /** There is only one in the whole world, so it never disappears when it lies on the ground. */
    @Override
    public int getEntityLifespan(ItemStack stack, Level level) { return Integer.MAX_VALUE; }

    @Override
    public void appendHoverText(ItemStack stack, Item.TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        tooltip.accept(Component.translatable("tooltip.tenrings.use").withStyle(s -> s.withColor(0xAAAAAA)));
        tooltip.accept(Component.translatable("tooltip.tenrings.throw").withStyle(s -> s.withColor(0xAAAAAA)));
        int rings = rings(stack);
        if (count(rings) > 1) tooltip.accept(Component.translatable("tooltip.tenrings.scroll").withStyle(s -> s.withColor(0x55FFFF)));
        for (int i : powers(stack)) {
            tooltip.accept(Component.literal(" ").append(RingPower.name(i)).append(": ").append(Component.translatable("power.tenrings." + RingPower.id(i) + ".info")).withStyle(s -> s.withColor(RingPower.color(i))));
        }
        if (rings != RingPower.ALL) tooltip.accept(Component.translatable("tooltip.tenrings.anvil").withStyle(s -> s.withColor(0xAAAAAA)));
    }
}
