package com.tenrings.entity;

import com.tenrings.Config;
import com.tenrings.TenRings;
import com.tenrings.power.Fx;
import com.tenrings.power.RingPower;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableProjectile;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * One ring that has left your arm. Server and client both calculate the way by themselves, so it always looks smooth.
 *
 *  THROWN  flies to where you looked, and comes back to you. Hits on both ways
 *  RETURN  comes back to you from the ground
 *  SHIELD  turns around you
 *  ABOVE   turns above you, before all ten hit together
 *
 * And each ring does its own power:
 *  PUNCH   flies forward and gets bigger                      (power)
 *  HOOP    you jump through it                                (movement)
 *  GUN     stays in front of your eyes, the fire comes out    (fire)
 *  WAVE    falls to the ground and grows into a big circle    (ice)
 *  ZAP     flies from enemy to enemy                          (lightning)
 *  LIFT    pulls enemies up and falls down together with them (gravity)
 *  HEAL    goes up and down around you                        (life)
 *  GATE    a door in the air                                  (space)
 *  CLOCK   lies on the ground around you                      (time)
 */
public class FlyingRing extends ThrowableProjectile {
    public static final int THROWN = 0, SHIELD = 1, RETURN = 2, ABOVE = 3,
            PUNCH = 10, HOOP = 11, GUN = 12, WAVE = 13, ZAP = 14, LIFT = 16, HEAL = 17, GATE = 18, CLOCK = 19;
    /** WAVE: the ring needs so long to reach the ground. LIFT: when it falls down, and when it hits the ground. */
    public static final int WAVE_FALL = 6, LIFT_FALL = 28, LIFT_HIT = 32;
    private static final double OUT = 9.0, BACK = 10.0, DELAY = 0.45;
    /** After so many ticks all of them are back. */
    public static final int THROW_TICKS = 24;

    private static final EntityDataAccessor<Integer> DATA_RING = SynchedEntityData.defineId(FlyingRing.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_MODE = SynchedEntityData.defineId(FlyingRing.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> DATA_PLACE = SynchedEntityData.defineId(FlyingRing.class, EntityDataSerializers.INT); // place * 100 + how many
    private static final EntityDataAccessor<Float> DATA_X = SynchedEntityData.defineId(FlyingRing.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_Y = SynchedEntityData.defineId(FlyingRing.class, EntityDataSerializers.FLOAT);
    private static final EntityDataAccessor<Float> DATA_Z = SynchedEntityData.defineId(FlyingRing.class, EntityDataSerializers.FLOAT);

    /** Client: which rings of which player are in the air right now, so that they aren't on his arms at the same time. */
    private static final Map<Integer, long[]> IN_THE_AIR = new HashMap<>();

    private int life = 100;
    private Vec3 start;
    private final Set<UUID> hitOut = new HashSet<>(), hitBack = new HashSet<>();

    public FlyingRing(EntityType<? extends FlyingRing> type, Level level) {
        super(type, level);
        this.noPhysics = true;
    }

    private static FlyingRing make(ServerLevel level, ServerPlayer owner, int ring, int mode, int place, int count) {
        FlyingRing flying = new FlyingRing(TenRings.FLYING_RING.get(), level);
        flying.setOwner(owner);
        flying.entityData.set(DATA_RING, ring);
        flying.entityData.set(DATA_MODE, mode);
        flying.entityData.set(DATA_PLACE, place * 100 + count);
        return flying;
    }

    public static void toss(ServerLevel level, ServerPlayer owner, int ring, int place, int count, Vec3 end) {
        FlyingRing flying = make(level, owner, ring, THROWN, place, count);
        Vec3 from = owner.getEyePosition().add(owner.getLookAngle().scale(0.6)).subtract(0.0, 0.4, 0.0), way = end.subtract(from);
        flying.setPos(from.x, from.y, from.z);
        flying.start = from;
        flying.life = THROW_TICKS;
        flying.entityData.set(DATA_X, (float) way.x);
        flying.entityData.set(DATA_Y, (float) way.y);
        flying.entityData.set(DATA_Z, (float) way.z);
        level.addFreshEntity(flying);
    }

    /** Flies from the ground back to its owner. */
    public static void comeBack(ServerLevel level, ServerPlayer owner, int ring, int place, int count, Vec3 from) {
        FlyingRing flying = make(level, owner, ring, RETURN, place, count);
        flying.setPos(from.x, from.y, from.z);
        flying.start = from;
        flying.life = (int) (4 + BACK + place * DELAY);
        level.addFreshEntity(flying);
    }

    /** Turns around its owner for so many ticks. */
    public static void around(ServerLevel level, ServerPlayer owner, int ring, int place, int count, int mode, int ticks) {
        FlyingRing flying = make(level, owner, ring, mode, place, count);
        flying.life = ticks;
        Vec3 at = flying.placeAround(owner, 0);
        flying.setPos(at.x, at.y, at.z);
        level.addFreshEntity(flying);
    }

    /** This ring does its power. What x, y and z mean is different for each: see castPlace. */
    public static FlyingRing cast(ServerLevel level, ServerPlayer owner, RingPower ring, int mode, Vec3 start, Vec3 xyz, int ticks) {
        FlyingRing flying = make(level, owner, ring.ordinal(), mode, 0, 1);
        flying.life = ticks;
        flying.start = start;
        flying.setPos(start.x, start.y, start.z);
        flying.aim(xyz);
        level.addFreshEntity(flying);
        return flying;
    }

    private void aim(Vec3 xyz) {
        this.entityData.set(DATA_X, (float) xyz.x);
        this.entityData.set(DATA_Y, (float) xyz.y);
        this.entityData.set(DATA_Z, (float) xyz.z);
    }

    /** ZAP: fly to this place now. */
    public void goTo(Vec3 place) { this.aim(place.subtract(this.start)); }

    private Vec3 xyz() { return new Vec3(this.entityData.get(DATA_X), this.entityData.get(DATA_Y), this.entityData.get(DATA_Z)); }

    /** This one ring is back on his arm. */
    public static void callBack(ServerLevel level, ServerPlayer owner, RingPower which) {
        for (FlyingRing ring : level.getEntitiesOfClass(FlyingRing.class, owner.getBoundingBox().inflate(60.0), r -> r.getOwner() == owner && r.getRing() == which.ordinal())) ring.discard();
    }

    /** All rings of this player are back on his arms. */
    public static void callBack(ServerLevel level, ServerPlayer owner) {
        for (FlyingRing ring : level.getEntitiesOfClass(FlyingRing.class, owner.getBoundingBox().inflate(60.0), r -> r.getOwner() == owner)) ring.discard();
    }

    public int getRing() { return Math.floorMod(this.entityData.get(DATA_RING), RingPower.COUNT); }

    public int getMode() { return this.entityData.get(DATA_MODE); }

    /** Client only. */
    public static boolean isInTheAir(Entity owner, int ring) {
        long[] last = IN_THE_AIR.get(owner.getId());
        long ago = last == null ? 100 : owner.level().getGameTime() - last[ring];
        return ago >= 0 && ago <= 2;
    }

    // ------------------------------------------------------------------ the way

    /** Where all ten rings meet before they hit together: in front of him and above, so that he can see them too. */
    public static Vec3 above(Entity owner) {
        double yaw = Math.toRadians(owner.getYRot());
        return owner.position().add(-Math.sin(yaw) * 3.2, 3.0, Math.cos(yaw) * 3.2);
    }

    /** Where a ring is that does its power. */
    private Vec3 castPlace(Entity owner, int t) {
        Vec3 v = this.xyz();
        return switch (this.getMode()) {
            case PUNCH -> this.start.add(v.scale(1.5 + t * 1.3));                                        // v = where he looked
            case HOOP -> owner.getBoundingBox().getCenter().add(v.scale(1.8 - t * 0.35));                 // v = where he jumps
            case GUN -> owner.getEyePosition().add(owner.getLookAngle().scale(1.7));
            case WAVE -> this.start.add(0.0, t < WAVE_FALL ? 3.2 * (1.0 - t * t / (double) (WAVE_FALL * WAVE_FALL)) + 0.1 : 0.1, 0.0); // v.x = how big
            case ZAP -> this.position().add(this.start.add(v).subtract(this.position()).scale(0.6));      // v = the next enemy
            case LIFT -> this.start.add(0.0, t < LIFT_FALL ? 0.2 + Math.min(1.0, t / 14.0) * 6.0 : Math.max(0.1, 6.2 - (t - LIFT_FALL + 1) * 1.6), 0.0);
            case HEAL -> owner.position().add(0.0, 1.0 - Math.cos(t * 0.32) * 0.95, 0.0);
            case GATE -> this.start.add(v.scale(1.2 - t * 0.1));                                          // v = where he looked
            default -> this.start.add(0.0, 0.08, 0.0);                                                    // CLOCK
        };
    }

    /** Client: how big the ring is, from the middle to the outside. 0.375 is the normal size. */
    public float radius(float t) {
        return switch (this.getMode()) {
            case PUNCH -> 1.0F + t * 0.32F;
            case HOOP -> 1.15F;
            case GUN -> 0.62F * Math.min(1.0F, 0.2F + t / 5.0F);
            case WAVE -> t < WAVE_FALL ? 0.8F : Math.min(this.entityData.get(DATA_X), 1.0F + (t - WAVE_FALL) * 1.1F);
            case ZAP -> 0.6F;
            case LIFT -> 3.0F * Math.min(1.0F, t / 8.0F);
            case HEAL -> 0.95F;
            case GATE -> 1.5F * (float) Math.sin(Math.PI * Math.clamp((t + 1.0F) / 15.0F, 0.0F, 1.0F));
            case CLOCK -> 6.0F * Math.min(1.0F, t / 8.0F);
            default -> 0.375F;
        };
    }

    /** Client: where the hole of the ring looks at. Null = it just turns in the air. */
    public Vec3 hole() {
        return switch (this.getMode()) {
            case PUNCH, HOOP, GATE -> this.xyz();
            case GUN -> this.getOwner() == null ? null : this.getOwner().getLookAngle();
            case WAVE, LIFT, HEAL, CLOCK -> new Vec3(0.0, 1.0, 0.0);
            default -> null;
        };
    }

    private Vec3 placeAround(Entity owner, int time) {
        int place = this.entityData.get(DATA_PLACE) / 100, count = Math.max(1, this.entityData.get(DATA_PLACE) % 100);
        double part = Math.PI * 2.0 * place / count;
        return switch (this.getMode()) {
            case ABOVE -> {
                double a = time * 0.12 + time * time * 0.004 + part, up = Math.min(1.0, time / 14.0);
                yield above(owner).scale(up).add(owner.position().add(0.0, 1.0, 0.0).scale(1.0 - up)).add(Math.cos(a) * 1.7 * up, 0.0, Math.sin(a) * 1.7 * up);
            }
            default -> {
                double a = time * 0.38 + part;
                yield owner.position().add(Math.cos(a) * 1.7, 0.75 + Math.sin(time * 0.2 + part * 2.0) * 0.45, Math.sin(a) * 1.7);
            }
        };
    }

    private Vec3 placeThrown(Entity owner, double t) {
        int place = this.entityData.get(DATA_PLACE) / 100, count = Math.max(1, this.entityData.get(DATA_PLACE) % 100);
        Vec3 way = new Vec3(this.entityData.get(DATA_X), this.entityData.get(DATA_Y), this.entityData.get(DATA_Z));
        t = Math.max(0.0, t - place * DELAY);
        Vec3 look = way.length() < 0.01 ? new Vec3(0.0, 0.0, 1.0) : way.normalize();
        Vec3 side = Math.abs(look.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : look.cross(new Vec3(0.0, 1.0, 0.0)).normalize(), up = side.cross(look);
        double a = Math.PI * 2.0 * place / count, wide = count == 1 ? 0.5 : 1.7;
        Vec3 curve = side.scale(Math.cos(a) * wide).add(up.scale(Math.sin(a) * wide * 0.6)), end = this.start.add(way);
        if (t < OUT) {
            double u = t / OUT, far = 1.0 - (1.0 - u) * (1.0 - u);
            return this.start.add(way.scale(far)).add(curve.scale(Math.sin(Math.PI * far)));
        }
        double u = Math.min(1.0, (t - OUT) / BACK), near = u * u;
        Vec3 hand = owner.position().add(0.0, owner.getBbHeight() * 0.6, 0.0);
        return end.add(hand.subtract(end).scale(near)).add(curve.scale(-Math.sin(Math.PI * near)));
    }

    @Override
    public void tick() {
        this.baseTick();
        if (this.start == null) this.start = this.position();
        Entity owner = this.getOwner();
        if (this.level() instanceof ServerLevel && (owner == null || !owner.isAlive() || owner.level() != this.level() || this.tickCount > this.life)) {
            this.discard();
            return;
        }
        if (owner == null) return;
        Vec3 before = this.position(), now = this.getMode() == THROWN ? this.placeThrown(owner, this.tickCount) : this.getMode() == RETURN ? this.placeThrown(owner, this.tickCount + OUT - 4.0) : this.getMode() >= PUNCH ? this.castPlace(owner, this.tickCount) : this.placeAround(owner, this.tickCount);
        this.setPos(now.x, now.y, now.z);
        if (this.level().isClientSide()) {
            IN_THE_AIR.computeIfAbsent(owner.getId(), id -> new long[RingPower.COUNT])[this.getRing()] = this.level().getGameTime();
            if (this.getMode() == THROWN ? now.distanceToSqr(owner.getEyePosition()) > 6.0 : this.getMode() < PUNCH && this.tickCount % 3 == 0) {
                this.level().addParticle(Fx.dust(RingPower.color(this.getRing()), 0.8F), now.x, now.y + 0.1, now.z, 0.0, 0.0, 0.0);
            }
            return;
        }
        if (!(this.level() instanceof ServerLevel level) || !(owner instanceof ServerPlayer player)) return;
        if (this.getMode() == THROWN) {
            this.hit(level, player, before, now);
            if (this.tickCount - this.entityData.get(DATA_PLACE) / 100 * DELAY >= OUT + BACK) this.discard(); // back on his arm
        }
    }

    private void hit(ServerLevel level, ServerPlayer player, Vec3 before, Vec3 now) {
        double t = this.tickCount - this.entityData.get(DATA_PLACE) / 100 * DELAY;
        if (t <= 0.0) return;
        Set<UUID> hit = t < OUT ? this.hitOut : this.hitBack;
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(before, now).inflate(0.7), e -> Fx.mayHurt(player, e))) {
            if (hit.contains(e.getUUID()) || e.getBoundingBox().inflate(0.65).clip(before, now).isEmpty() && !e.getBoundingBox().inflate(0.65).contains(now)) continue;
            hit.add(e.getUUID());
            int count = Math.max(1, this.entityData.get(DATA_PLACE) % 100); // the damage is for the whole throw, and each ring has its part
            if (!Fx.hurt(level, player, e, Config.THROW_DAMAGE.get() * (1.0 + Config.THROW_BONUS.get() * (count - 1)) / count)) continue;
            Vec3 way = Fx.flat(now.subtract(before));
            if (e.getBbHeight() < 5.0F) {
                e.setDeltaMovement(e.getDeltaMovement().add(way.x * 0.12, 0.05, way.z * 0.12));
                e.hurtMarked = true;
            }
            level.sendParticles(ParticleTypes.CRIT, now.x, now.y, now.z, 8, 0.15, 0.15, 0.15, 0.25);
            Fx.sound(level, now, SoundEvents.AMETHYST_BLOCK_CHIME, 0.8F, 1.4F + this.random.nextFloat() * 0.4F);
        }
    }

    // ------------------------------------------------------------------ entity basics

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(DATA_RING, 0);
        builder.define(DATA_MODE, THROWN);
        builder.define(DATA_PLACE, 1);
        builder.define(DATA_X, 0.0F);
        builder.define(DATA_Y, 0.0F);
        builder.define(DATA_Z, 0.0F);
    }

    @Override
    protected boolean canHitEntity(Entity e) { return false; }

    @Override
    public boolean canUsePortal(boolean ignorePassenger) { return false; }

    @Override
    protected double getDefaultGravity() { return 0.0; }
}
