package com.tenrings.power;

import com.tenrings.Config;
import com.tenrings.TenRings;
import com.tenrings.entity.FlyingRing;
import com.tenrings.item.RingsItem;
import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.entity.living.LivingHurtEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Everything that goes on for a while: long powers, the shield, and flying with ten rings. */
public final class Wearer {
    private Wearer() {}

    /** A power that takes more than one tick. */
    @FunctionalInterface
    interface Effect {
        /** time = 0, 1, 2... Returns true when it is over. */
        boolean tick(ServerLevel level, ServerPlayer player, int time);
    }

    private static final class Running {
        final Effect effect;
        int time;

        Running(Effect effect) { this.effect = effect; }
    }

    private static final Map<UUID, List<Running>> RUNNING = new HashMap<>();
    private static final Map<UUID, Integer> SHIELD = new HashMap<>(), THROWN = new HashMap<>(), FEET = new HashMap<>();
    private static final Set<UUID> WITH_TEN = new HashSet<>();
    /** In the player's data, so that he can't keep flying after he has left the game. */
    private static final String FLIES = "TenRingsFlight";

    static void run(ServerPlayer player, Effect effect) {
        RUNNING.computeIfAbsent(player.getUUID(), id -> new ArrayList<>()).add(new Running(effect));
    }

    private static int now(ServerPlayer player) { return player.level().getServer().getTickCount(); }

    static void shield(ServerPlayer player, int ticks) { SHIELD.put(player.getUUID(), now(player) + ticks); }

    private static boolean has(Map<UUID, Integer> map, ServerPlayer player) {
        Integer until = map.get(player.getUUID());
        int left = until == null ? 0 : until - now(player);
        return left > 0 && left < 20 * 60;
    }

    // ------------------------------------------------------------------ every tick

    public static void tick(ServerPlayer player) {
        ServerLevel level = player.level();
        UUID id = player.getUUID();
        List<Running> running = RUNNING.get(id);
        if (running != null) {
            for (Running r : List.copyOf(running)) {
                if (!player.isAlive() || r.effect.tick(level, player, r.time++)) running.remove(r);
            }
            if (running.isEmpty()) RUNNING.remove(id);
        }
        ItemStack held = RingsItem.held(player);
        int rings = RingsItem.rings(held);
        if ((rings & RingPower.MOVEMENT.bit()) != 0 || (rings & RingPower.GRAVITY.bit()) != 0) player.resetFallDistance(); // these two don't let you fall
        fly(level, player, rings);
        if (rings == RingPower.ALL && WITH_TEN.add(id)) {
            AdvancementHolder advancement = level.getServer().getAdvancements().get(TenRings.id("ten_rings"));
            if (advancement != null) player.getAdvancements().award(advancement, "done");
        }
    }

    private static void fly(ServerLevel level, ServerPlayer player, int rings) {
        boolean may = rings == RingPower.ALL && Config.FLIGHT.get();
        boolean mine = player.getPersistentData().getBooleanOr(FLIES, false);
        if (may && !player.getAbilities().mayfly) {
            player.getAbilities().mayfly = true;
            player.getPersistentData().putBoolean(FLIES, true);
            player.onUpdateAbilities();
        } else if (!may && mine) {
            player.getPersistentData().putBoolean(FLIES, false);
            if (!player.isCreative() && !player.isSpectator()) {
                player.getAbilities().mayfly = false;
                player.getAbilities().flying = false;
                player.resetFallDistance();
                player.onUpdateAbilities();
            }
        }
        if (!may || !player.getAbilities().flying || player.isSpectator()) {
            FEET.remove(player.getUUID()); // so that they come at once when he flies again
            return;
        }
        player.resetFallDistance();
        if (has(FEET, player) || has(THROWN, player) || has(SHIELD, player)) return;
        FEET.put(player.getUUID(), now(player) + 100); // the rings carry him: they turn below his feet
        for (int i = 0; i < RingPower.COUNT; i++) FlyingRing.around(level, player, i, i, RingPower.COUNT, FlyingRing.FEET, 100);
    }

    public static void onHurt(LivingHurtEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer player) || !has(SHIELD, player)) return;
        event.setAmount(event.getAmount() * 0.15F);
        ServerLevel level = player.level();
        Vec3 c = player.getBoundingBox().getCenter();
        level.sendParticles(ParticleTypes.CRIT, c.x, c.y, c.z, 14, 0.7, 0.7, 0.7, 0.3);
        Fx.sound(level, c, SoundEvents.ANVIL_LAND, 0.5F, 1.8F);
    }

    // ------------------------------------------------------------------ left-click

    /** All rings fly to where he looks, and come back. */
    public static void throwRings(ServerPlayer player) {
        ItemStack stack = player.getMainHandItem();
        int rings = RingsItem.rings(stack);
        if (rings == 0 || player.isSpectator() || !player.isAlive() || has(THROWN, player)) return;
        THROWN.put(player.getUUID(), now(player) + FlyingRing.THROW_TICKS + 3);
        ServerLevel level = player.level();
        FlyingRing.callBack(level, player);
        FEET.remove(player.getUUID());
        List<Integer> own = new ArrayList<>();
        for (int i = 0; i < RingPower.COUNT; i++) {
            if ((rings & 1 << i) != 0) own.add(i);
        }
        Vec3 from = player.getEyePosition(), end = Fx.end(level, player, from, player.getLookAngle(), 20.0);
        for (int n = 0; n < own.size(); n++) FlyingRing.toss(level, player, own.get(n), n, own.size(), end);
        Fx.sound(level, from, SoundEvents.PLAYER_ATTACK_SWEEP, 1.0F, 0.7F + 0.05F * own.size());
        Fx.sound(level, from, SoundEvents.AMETHYST_BLOCK_CHIME, 1.2F, 0.8F);
    }

    public static void forget(ServerPlayer player) {
        UUID id = player.getUUID();
        RUNNING.remove(id);
        SHIELD.remove(id);
        THROWN.remove(id);
        FEET.remove(id);
        WITH_TEN.remove(id);
    }
}
