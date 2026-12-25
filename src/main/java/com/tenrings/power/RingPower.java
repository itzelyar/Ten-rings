package com.tenrings.power;

import com.tenrings.Config;
import net.minecraft.network.chat.Component;

/** The ten rings, in this order also on your arms: even ones on the right arm, odd ones on the left arm. */
public enum RingPower {
    //         color      seconds until it is ready again, ticks its ring is away
    POWER(     0xF23C3C,  4,   10),
    MOVEMENT(  0x6CF5CF,  0.8, 10),
    FIRE(      0xFF8A1E,  6,   42),
    ICE(       0x8FE3FF,  7,   20),
    LIGHTNING( 0xFFE94A,  6,   28),
    PROTECTION(0x4F7BFF,  14,  0),
    GRAVITY(   0x9A4DFF,  7,   40),
    LIFE(      0x57E05A,  18,  40),
    SPACE(     0xE655E0,  1.5, 14),
    TIME(      0xF4F4F4,  20,  120);

    /** The place after the last ring in the bar: all ten together. */
    public static final int ULTIMATE = 10;
    public static final int COUNT = 10, ALL = (1 << COUNT) - 1;
    public static final int ULTIMATE_COLOR = 0xFFC83C;
    private static final double ULTIMATE_SECONDS = 45;

    private final int color;
    private final double seconds;
    private final int away;

    RingPower(int color, double seconds, int away) {
        this.color = color;
        this.seconds = seconds;
        this.away = away;
    }

    public String id() { return this.name().toLowerCase(java.util.Locale.ROOT); }

    public int bit() { return 1 << this.ordinal(); }

    // ---- by number, so that number 10 (all together) works too

    public static String id(int index) { return index == ULTIMATE ? "ten_rings" : values()[index].id(); }

    public static int color(int index) { return index == ULTIMATE ? ULTIMATE_COLOR : values()[index].color; }

    public static Component name(int index) { return Component.translatable("power.tenrings." + id(index)); }

    /** More rings make every power stronger. */
    public static double strength(int count) { return 1.0 + Config.BONUS_PER_RING.get() * (count - 1); }

    public static int shieldTicks(int count) { return (int) (100 * Math.min(1.6, strength(count))); }

    /** For so many ticks the ring is busy with this power, so you can't throw it. */
    public static int away(int index, int count) {
        if (index == ULTIMATE) return 60;
        return index == PROTECTION.ordinal() ? shieldTicks(count) : values()[index].away;
    }

    /** Ticks. */
    public static int cooldown(int index) {
        return (int) Math.round((index == ULTIMATE ? ULTIMATE_SECONDS : values()[index].seconds) * 20.0 * Config.COOLDOWN.get());
    }
}
