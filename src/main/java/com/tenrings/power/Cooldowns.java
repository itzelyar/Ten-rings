package com.tenrings.power;

import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** When each power is ready again. The server decides, the client counts for itself so that the bar can show it. */
public final class Cooldowns {
    private Cooldowns() {}

    private static final int SLOTS = RingPower.COUNT + 1;
    /** In singleplayer both sides are the same program, so each has its own list. */
    private static final Map<UUID, long[]> SERVER = new HashMap<>(), CLIENT = new HashMap<>();

    private static long[] times(Player player) {
        return (player.level().isClientSide() ? CLIENT : SERVER).computeIfAbsent(player.getUUID(), id -> new long[SLOTS]);
    }

    /** Ticks. */
    public static int left(Player player, int power) {
        long left = times(player)[power] - player.level().getGameTime();
        return left > RingPower.cooldown(power) ? 0 : (int) Math.max(0, left); // too much: this is another world with another clock
    }

    public static void start(Player player, int power) {
        times(player)[power] = player.level().getGameTime() + (player.isCreative() ? Math.min(10, RingPower.cooldown(power)) : RingPower.cooldown(power));
    }
}
