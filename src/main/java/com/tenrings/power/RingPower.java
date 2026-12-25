package com.tenrings.power;

import com.tenrings.Config;
import net.minecraft.network.chat.Component;

/** The ten rings, in this order also on your arms: even ones on the right arm, odd ones on the left arm. */
public enum RingPower {
    //         color      seconds until it is ready again
    POWER(     0xF23C3C,  4),
    MOVEMENT(  0x6CF5CF,  1.5),
    FIRE(      0xFF8A1E,  5),
    ICE(       0x8FE3FF,  8),
    LIGHTNING( 0xFFE94A,  5),
    PROTECTION(0x4F7BFF,  14),
    GRAVITY(   0x9A4DFF,  8),
    LIFE(      0x57E05A,  15),
    SPACE(     0xE655E0,  3),
    TIME(      0xF4F4F4,  20);

    /** The place after the last ring in the bar: all ten together. */
    public static final int ULTIMATE = 10;
    public static final int COUNT = 10, ALL = (1 << COUNT) - 1;
    public static final int ULTIMATE_COLOR = 0xFFC83C;
    private static final double ULTIMATE_SECONDS = 45;

    private final int color;
    private final double seconds;

    RingPower(int color, double seconds) {
        this.color = color;
        this.seconds = seconds;
    }

    public String id() { return this.name().toLowerCase(java.util.Locale.ROOT); }

    public int bit() { return 1 << this.ordinal(); }

    // ---- by number, so that number 10 (all together) works too

    public static String id(int index) { return index == ULTIMATE ? "ten_rings" : values()[index].id(); }

    public static int color(int index) { return index == ULTIMATE ? ULTIMATE_COLOR : values()[index].color; }

    public static Component name(int index) { return Component.translatable("power.tenrings." + id(index)); }

    /** Ticks. */
    public static int cooldown(int index) {
        return (int) Math.round((index == ULTIMATE ? ULTIMATE_SECONDS : values()[index].seconds) * 20.0 * Config.COOLDOWN.get());
    }
}
