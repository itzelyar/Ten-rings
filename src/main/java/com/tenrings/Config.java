package com.tenrings;

import net.minecraftforge.common.ForgeConfigSpec;

/** config/tenrings-common.toml */
public final class Config {
    private Config() {}

    private static final ForgeConfigSpec.Builder B = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.BooleanValue SHRINES = B
            .comment("true = there are ten Ring Shrines around the spawn, one for each Magic Stone")
            .define("ringShrines", true);
    public static final ForgeConfigSpec.IntValue SHRINE_AREA = B
            .comment("How big the area with the ten Ring Shrines is (2000 = 2000 x 2000 blocks around the spawn, so never more than 1000 blocks away). Shrines that are already built stay where they are")
            .defineInRange("ringShrineAreaSize", 2000, 300, 100000);
    public static final ForgeConfigSpec.DoubleValue RETURN_DISTANCE = B
            .comment("Rings on the ground come back to you, but not when another player is so many blocks close to them. 0 = they never come back")
            .defineInRange("returnDistance", 15.0, 0.0, 1000.0);
    public static final ForgeConfigSpec.DoubleValue THROW_DAMAGE = B
            .comment("Left-click: damage of the whole throw with one ring. It can hit on its way out and again on its way back")
            .defineInRange("throwDamage", 4.0, 0.0, 1000.0);
    public static final ForgeConfigSpec.DoubleValue THROW_BONUS = B
            .comment("Left-click: every other ring you throw makes the whole throw this much stronger (0.2 = 20%, so ten rings do about 11 damage)")
            .defineInRange("throwBonusPerRing", 0.2, 0.0, 10.0);
    public static final ForgeConfigSpec.DoubleValue POWER_DAMAGE = B
            .comment("Damage of all powers. 1.0 = normal, 2.0 = twice as much")
            .defineInRange("powerDamageFactor", 1.0, 0.0, 100.0);
    public static final ForgeConfigSpec.DoubleValue BONUS_PER_RING = B
            .comment("Every other ring you have makes all powers this much stronger (0.12 = 12%, so with ten rings they are about twice as strong)")
            .defineInRange("bonusPerRing", 0.12, 0.0, 10.0);
    public static final ForgeConfigSpec.DoubleValue ULTIMATE_DAMAGE = B
            .comment("Damage of the attack with all ten rings together")
            .defineInRange("tenRingsDamage", 80.0, 0.0, 10000.0);
    public static final ForgeConfigSpec.DoubleValue COOLDOWN = B
            .comment("How long you wait until a power is ready again. 1.0 = normal, 0.5 = half as long")
            .defineInRange("cooldownFactor", 1.0, 0.0, 100.0);

    public static final ForgeConfigSpec SPEC = B.build();
}
