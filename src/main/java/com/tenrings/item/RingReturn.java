package com.tenrings.item;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tenrings.Config;
import com.tenrings.TenRings;
import com.tenrings.entity.FlyingRing;
import com.tenrings.power.Fx;
import com.tenrings.power.RingPower;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingDropsEvent;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Consumer;

/**
 * Rings that lie on the ground come back to the last player who had them. But not when another player is close to them:
 * then he can take them.
 * Rings on their way are remembered by the world, so they also find a player who is dead, far away, in the Nether or offline.
 */
public final class RingReturn extends SavedData {
    private static final class Waiting {
        private static final Codec<Waiting> CODEC = RecordCodecBuilder.create(i -> i.group(
                Codec.STRING.fieldOf("owner").forGetter(w -> w.owner.toString()),
                ItemStack.CODEC.fieldOf("rings").forGetter(w -> w.stack)
        ).apply(i, (owner, stack) -> new Waiting(UUID.fromString(owner), stack, 0)));

        private final UUID owner;
        private final ItemStack stack;
        /** Ticks until they are there. */
        private int flight;

        private Waiting(UUID owner, ItemStack stack, int flight) {
            this.owner = owner;
            this.stack = stack;
            this.flight = flight;
        }
    }

    /** Rings lie on the ground for 2 seconds first. */
    private static final int LIE = 40, FLIGHT = 14;
    /** So far away you can see them fly. */
    private static final double VISIBLE = 48.0;

    private static final Codec<RingReturn> CODEC = Waiting.CODEC.listOf().xmap(RingReturn::new, r -> r.waiting);
    private static final SavedDataType<RingReturn> TYPE = new SavedDataType<>(TenRings.id("returning_rings"), RingReturn::new, CODEC, null);

    private final List<Waiting> waiting = new ArrayList<>();

    private RingReturn() {}

    private RingReturn(List<Waiting> waiting) { this.waiting.addAll(waiting); }

    private static RingReturn get(ServerLevel level) { return level.getServer().overworld().getDataStorage().computeIfAbsent(TYPE); }

    public static void register() { LivingDropsEvent.BUS.addListener((Consumer<LivingDropsEvent>) RingReturn::onDeath); }

    private static boolean isOn() { return Config.RETURN_DISTANCE.get() > 0.0; }

    /** Is another player close, who could take them? */
    private static boolean somebodyElse(ServerLevel level, Vec3 at, UUID owner) {
        double distance = Config.RETURN_DISTANCE.get();
        for (ServerPlayer p : level.players()) {
            if (!p.getUUID().equals(owner) && p.isAlive() && !p.isSpectator() && p.position().distanceToSqr(at) <= distance * distance) return true;
        }
        return false;
    }

    private void add(UUID owner, ItemStack stack, int flight) {
        this.waiting.add(new Waiting(owner, stack, flight));
        this.setDirty();
    }

    // ------------------------------------------------------------------ away from the ground

    /** Every tick for rings that lie somewhere. True = they are on their way back now. */
    static boolean onGround(ItemStack stack, ItemEntity item) {
        if (!(item.level() instanceof ServerLevel level) || !isOn() || item.isRemoved()) return false;
        UUID owner = RingsItem.owner(stack);
        if (owner == null && item.getOwner() instanceof ServerPlayer player) owner = player.getUUID();
        if (owner == null) return false;
        boolean lost = item.getY() < level.getMinY(); // nobody can take them out of the void
        if (!lost && (item.tickCount < LIE || somebodyElse(level, item.position(), owner))) return false;
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
        int flight = 0;
        if (player != null && player.isAlive() && player.level() == level && player.distanceTo(item) < VISIBLE) {
            flight = FLIGHT;
            List<Integer> rings = RingsItem.powers(stack).stream().filter(i -> i < RingPower.COUNT).toList();
            for (int i = 0; i < rings.size(); i++) FlyingRing.comeBack(level, player, rings.get(i), i, rings.size(), item.position().add(0.0, 0.3, 0.0));
            Fx.sound(level, item.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 0.8F);
        }
        get(level).add(owner, stack.copy(), flight);
        item.discard();
        return true;
    }

    /** You died, and nobody else is there: the rings don't even fall on the ground. */
    private static void onDeath(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !isOn() || somebodyElse(player.level(), player.position(), player.getUUID())) return;
        event.getDrops().removeIf(item -> {
            if (RingsItem.rings(item.getItem()) == 0) return false;
            get(player.level()).add(player.getUUID(), item.getItem().copy(), 0);
            return true;
        });
    }

    // ------------------------------------------------------------------ back to the player

    public static void tick(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return;
        RingReturn all = get(player.level());
        if (all.waiting.isEmpty()) return;
        for (Waiting w : List.copyOf(all.waiting)) {
            if (!w.owner.equals(player.getUUID()) || w.flight-- > 0) continue;
            ItemStack rings = w.stack.copy();
            if (!player.getInventory().add(rings)) {
                if (player.tickCount % 100 == 0) player.sendOverlayMessage(Component.translatable("message.tenrings.no_room"));
                continue;
            }
            all.waiting.remove(w);
            all.setDirty();
            player.sendOverlayMessage(Component.translatable("message.tenrings.back"));
            Fx.sound(player.level(), player.position(), SoundEvents.AMETHYST_BLOCK_CHIME, 1.0F, 1.5F);
        }
    }
}
