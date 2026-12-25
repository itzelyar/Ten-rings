package com.tenrings.power;

import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** When each power is ready again. The server decides, the client counts for itself so that the bar can show it. */
public final class Cooldowns {
    private Cooldowns() {}

    /** After the powers: until when the rings are thrown, and until when one of them is busy with a power. */
    private static final int THROWN = RingPower.COUNT + 1, BUSY = THROWN + 1, SLOTS = BUSY + 1;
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

    // ---- either you throw your rings, or they use their powers

    private static int until(Player player, int slot) {
        long left = times(player)[slot] - player.level().getGameTime();
        return left > 400 ? 0 : (int) Math.max(0, left);
    }

    private static void away(Player player, int slot, int ticks) {
        long[] times = times(player);
        long now = player.level().getGameTime();
        times[slot] = Math.max(times[slot] > now + 400 ? 0 : times[slot], now + ticks);
    }

    /** late = so many ticks early is fine (the server can be a bit behind the client). */
    public static boolean canThrow(Player player, int late) { return until(player, THROWN) <= late && until(player, BUSY) <= late; }

    public static boolean canUse(Player player, int power, int late) {
        return until(player, THROWN) <= late && (power != RingPower.ULTIMATE || until(player, BUSY) <= late); // that one needs all rings
    }

    public static void thrown(Player player, int ticks) { away(player, THROWN, ticks); }

    public static void used(Player player, int power, int count) {
        away(player, BUSY, RingPower.away(power, count));
        if (power == RingPower.ULTIMATE) away(player, THROWN, RingPower.away(power, count));
    }

    public static void start(Player player, int power) {
        times(player)[power] = player.level().getGameTime() + (player.isCreative() ? Math.min(10, RingPower.cooldown(power)) : RingPower.cooldown(power));
    }
}
