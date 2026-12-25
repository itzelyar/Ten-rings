package com.tenrings.power;

import com.tenrings.Config;
import com.tenrings.entity.FlyingRing;
import com.tenrings.item.RingsItem;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;

/** What the ten rings can do. More rings make every power stronger. */
public final class Powers {
    private Powers() {}

    public static void use(ServerPlayer player, int power, int count) {
        ServerLevel level = player.level();
        double strength = 1.0 + Config.BONUS_PER_RING.get() * (count - 1);
        if (power == RingPower.ULTIMATE) {
            allTen(level, player);
            return;
        }
        switch (RingPower.values()[power]) {
            case POWER -> power(level, player, strength);
            case MOVEMENT -> movement(level, player);
            case FIRE -> fire(level, player, strength);
            case ICE -> ice(level, player, strength);
            case LIGHTNING -> lightning(level, player, strength, count);
            case PROTECTION -> protection(level, player, strength);
            case GRAVITY -> gravity(level, player, strength);
            case LIFE -> life(level, player, strength);
            case SPACE -> space(level, player);
            case TIME -> time(level, player);
        }
    }

    private static int color(RingPower power) { return RingPower.color(power.ordinal()); }

    /** You can't lift or push the really big ones, but they still take the damage. */
    private static boolean isHeavy(LivingEntity e) { return e.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE) >= 0.9 || e.getBbHeight() > 5.0F; }

    // ------------------------------------------------------------------ 1: power

    /** A punch into the air. The wave runs forward and throws everybody away. */
    private static void power(ServerLevel level, ServerPlayer player, double strength) {
        Vec3 from = player.getEyePosition().subtract(0.0, 0.3, 0.0), look = player.getLookAngle();
        Set<UUID> hit = new HashSet<>();
        Fx.sound(level, from, SoundEvents.WARDEN_SONIC_BOOM, 1.0F, 1.4F);
        Wearer.run(player, (l, p, t) -> {
            Vec3 c = from.add(look.scale(1.5 + t * 1.3));
            double r = 1.0 + t * 0.32;
            Vec3 side = Math.abs(look.y) > 0.95 ? new Vec3(1.0, 0.0, 0.0) : look.cross(new Vec3(0.0, 1.0, 0.0)).normalize(), up = side.cross(look);
            for (int i = 0; i < 22; i++) { // a ring that stands in the air
                double a = Math.PI * 2.0 * i / 22.0;
                Vec3 q = c.add(side.scale(Math.cos(a) * r)).add(up.scale(Math.sin(a) * r));
                l.sendParticles(Fx.dust(color(RingPower.POWER), 1.8F), q.x, q.y, q.z, 1, 0.0, 0.0, 0.0, 0.0);
            }
            l.sendParticles(ParticleTypes.EXPLOSION, c.x, c.y, c.z, 1, 0.0, 0.0, 0.0, 0.0);
            for (LivingEntity e : Fx.foes(l, p, c, r + 0.4)) {
                if (!hit.add(e.getUUID())) continue;
                Fx.hurt(l, p, e, 14.0 * strength);
                if (!isHeavy(e)) Fx.push(e, look.scale(1.5 + 0.5 * strength).add(0.0, 0.45, 0.0));
            }
            return t >= 7;
        });
    }

    // ------------------------------------------------------------------ 2: movement

    /** A dash to where you look. While sneaking: a jump high into the air. */
    private static void movement(ServerLevel level, ServerPlayer player) {
        Vec3 look = player.getLookAngle(), c = player.position().add(0.0, 0.6, 0.0);
        boolean jump = player.isShiftKeyDown();
        Fx.push(player, jump ? new Vec3(look.x * 0.5, 1.9, look.z * 0.5) : new Vec3(look.x * 2.3, look.y * 1.6 + 0.25, look.z * 2.3));
        player.resetFallDistance();
        level.sendParticles(ParticleTypes.CLOUD, c.x, c.y, c.z, 25, 0.4, 0.3, 0.4, 0.12);
        Fx.sound(level, c, SoundEvents.ENDER_DRAGON_FLAP, 1.0F, jump ? 0.8F : 1.4F);
        Wearer.run(player, (l, p, t) -> {
            p.resetFallDistance();
            Vec3 q = p.getBoundingBox().getCenter();
            if (t < 14) l.sendParticles(Fx.dust(color(RingPower.MOVEMENT), 1.5F), q.x, q.y, q.z, 6, 0.25, 0.5, 0.25, 0.0);
            return t > 100 || t > 5 && p.onGround();
        });
    }

    // ------------------------------------------------------------------ 3: fire

    /** A beam of fire for two seconds. It follows your eyes and goes through everybody. It never burns down blocks. */
    private static void fire(ServerLevel level, ServerPlayer player, double strength) {
        Fx.sound(level, player.position(), SoundEvents.FIRECHARGE_USE, 1.2F, 0.6F);
        Wearer.run(player, (l, p, t) -> {
            Vec3 eye = p.getEyePosition(), look = p.getLookAngle(), end = Fx.end(l, p, eye, look, 20.0), from = eye.add(look.scale(1.8)).subtract(0.0, 0.45, 0.0);
            Vec3 way = end.subtract(from);
            for (double d = 0.0; d < way.length(); d += 0.7) {
                Vec3 q = from.add(way.normalize().scale(d));
                double a = d * 1.3 - t * 0.9;
                l.sendParticles(ParticleTypes.FLAME, q.x + Math.cos(a) * 0.22, q.y + Math.sin(a) * 0.22, q.z + Math.cos(a + 1.0) * 0.22, 1, 0.03, 0.03, 0.03, 0.005);
            }
            l.sendParticles(ParticleTypes.LAVA, end.x, end.y, end.z, 1, 0.1, 0.1, 0.1, 0.0);
            if (t % 8 == 0) Fx.sound(l, eye, SoundEvents.BLAZE_SHOOT, 0.6F, 1.5F);
            if (t % 5 == 0) {
                for (LivingEntity e : Fx.foes(l, p, eye, 21.0)) {
                    Vec3 to = e.getBoundingBox().getCenter().subtract(eye);
                    double along = to.dot(look);
                    if (along < 0.0 || along > end.distanceTo(eye) + 0.8 || to.subtract(look.scale(along)).length() > 0.7 + e.getBbWidth() * 0.6 + e.getBbHeight() * 0.15) continue;
                    if (Fx.hurt(l, p, e, 4.0 * strength)) e.igniteForSeconds(4.0F);
                }
            }
            return t >= 40;
        });
    }

    // ------------------------------------------------------------------ 4: ice

    /** A wave of ice around you. Whoever it reaches can't move for some seconds. */
    private static void ice(ServerLevel level, ServerPlayer player, double strength) {
        Vec3 c = player.position();
        double reach = 7.0 + 2.0 * strength;
        int ticks = (int) (70 * strength);
        Set<UUID> hit = new HashSet<>();
        Fx.sound(level, c, SoundEvents.GLASS_BREAK, 1.4F, 0.6F);
        Fx.sound(level, c, SoundEvents.PLAYER_HURT_FREEZE, 1.4F, 0.7F);
        Wearer.run(player, (l, p, t) -> {
            double r = 1.0 + t * 1.1;
            Fx.ring(l, c, r, ParticleTypes.SNOWFLAKE, (int) (r * 7.0));
            Fx.ring(l, c.add(0.0, 0.5, 0.0), r, Fx.dust(color(RingPower.ICE), 1.8F), (int) (r * 4.0));
            for (LivingEntity e : Fx.foes(l, p, c, r + 1.0)) {
                if (!hit.add(e.getUUID())) continue;
                Fx.hurt(l, p, e, 7.0 * strength);
                e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, ticks, 6));
                e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, ticks, 1));
                e.setTicksFrozen(Math.max(e.getTicksFrozen(), 140 + ticks));
                if (!isHeavy(e)) Fx.push(e, Vec3.ZERO);
                Vec3 m = e.getBoundingBox().getCenter();
                l.sendParticles(ParticleTypes.SNOWFLAKE, m.x, m.y, m.z, 25, 0.4, 0.6, 0.4, 0.02);
            }
            return r > reach;
        });
    }

    // ------------------------------------------------------------------ 5: lightning

    /** Lightning out of your hand into the first enemy, and from there to the next one, and the next one... */
    private static void lightning(ServerLevel level, ServerPlayer player, double strength, int count) {
        Vec3 look = player.getLookAngle(), hand = player.getEyePosition().add(look.scale(0.8)).subtract(0.0, 0.35, 0.0);
        LivingEntity first = Fx.target(level, player, 26.0, 1.6);
        Fx.sound(level, hand, SoundEvents.LIGHTNING_BOLT_IMPACT, 1.2F, 1.5F);
        if (first == null) { // nobody is there: it hits the ground
            zap(level, hand, Fx.end(level, player, player.getEyePosition(), look, 26.0));
            return;
        }
        Set<UUID> hit = new HashSet<>();
        LivingEntity[] now = {first};
        Vec3[] from = {hand};
        int[] left = {4 + count};
        double[] damage = {13.0 * strength};
        Wearer.run(player, (l, p, t) -> {
            if (t % 2 != 0) return false;
            LivingEntity e = now[0];
            Vec3 c = e.getBoundingBox().getCenter();
            zap(l, from[0], c);
            hit.add(e.getUUID());
            Fx.hurt(l, p, e, damage[0]);
            l.sendParticles(ParticleTypes.ELECTRIC_SPARK, c.x, c.y, c.z, 30, 0.4, 0.6, 0.4, 0.4);
            Fx.sound(l, c, SoundEvents.LIGHTNING_BOLT_IMPACT, 0.8F, 1.7F);
            damage[0] *= 0.9;
            from[0] = c;
            LivingEntity next = null;
            for (LivingEntity other : Fx.foes(l, p, c, 9.0)) {
                if (!hit.contains(other.getUUID()) && (next == null || other.distanceTo(e) < next.distanceTo(e))) next = other;
            }
            now[0] = next;
            return next == null || --left[0] <= 0;
        });
    }

    private static void zap(ServerLevel level, Vec3 from, Vec3 to) {
        int parts = Math.max(2, (int) (from.distanceTo(to) / 1.6));
        Vec3 last = from;
        for (int i = 1; i <= parts; i++) {
            Vec3 p = from.add(to.subtract(from).scale(i / (double) parts));
            if (i < parts) p = p.add(level.getRandom().nextGaussian() * 0.3, level.getRandom().nextGaussian() * 0.3, level.getRandom().nextGaussian() * 0.3);
            Fx.line(level, last, p, Fx.dust(color(RingPower.LIGHTNING), 1.3F), 0.25, 0.0);
            level.sendParticles(ParticleTypes.ELECTRIC_SPARK, p.x, p.y, p.z, 3, 0.05, 0.05, 0.05, 0.1);
            last = p;
        }
    }

    // ------------------------------------------------------------------ 6: protection

    /** Rings turn around you. They take 85% of all damage, stop arrows and hurt whoever comes too close. */
    private static void protection(ServerLevel level, ServerPlayer player, double strength) {
        int ticks = (int) (100 * Math.min(1.6, strength));
        Wearer.shield(player, ticks);
        FlyingRing.callBack(level, player);
        int rings = Math.max(3, RingsItem.count(RingsItem.rings(RingsItem.held(player))));
        List<Integer> own = RingsItem.powers(RingsItem.held(player)).stream().filter(i -> i < RingPower.COUNT).toList();
        for (int i = 0; i < rings; i++) FlyingRing.around(level, player, own.isEmpty() ? RingPower.PROTECTION.ordinal() : own.get(i % own.size()), i, rings, FlyingRing.SHIELD, ticks);
        Fx.sound(level, player.position(), SoundEvents.BEACON_ACTIVATE, 1.0F, 1.6F);
        Wearer.run(player, (l, p, t) -> {
            Vec3 c = p.getBoundingBox().getCenter();
            for (Projectile shot : l.getEntitiesOfClass(Projectile.class, new AABB(c, c).inflate(3.0), s -> !(s instanceof FlyingRing) && s.getOwner() != p)) {
                Vec3 at = shot.position();
                if (shot.getDeltaMovement().dot(c.subtract(at)) <= 0.0) continue; // it flies away anyway
                l.sendParticles(ParticleTypes.CRIT, at.x, at.y, at.z, 12, 0.1, 0.1, 0.1, 0.3);
                Fx.sound(l, at, SoundEvents.ANVIL_LAND, 0.5F, 1.9F);
                shot.discard();
            }
            if (t % 10 == 0) {
                for (LivingEntity e : Fx.foes(l, p, c, 2.3)) {
                    Fx.hurt(l, p, e, 3.0 * strength);
                    if (!isHeavy(e)) Fx.push(e, Fx.flat(e.position().subtract(p.position())).scale(0.7).add(0.0, 0.25, 0.0));
                }
            }
            return t >= ticks;
        });
    }

    // ------------------------------------------------------------------ 7: gravity

    /** Lifts everybody around the place you look at, and then slams them into the ground. */
    private static void gravity(ServerLevel level, ServerPlayer player, double strength) {
        LivingEntity first = Fx.target(level, player, 18.0, 1.6);
        Vec3 c = first != null ? first.position() : Fx.end(level, player, player.getEyePosition(), player.getLookAngle(), 12.0);
        List<LivingEntity> caught = Fx.foes(level, player, c, 6.0 + strength);
        Fx.sound(level, c, SoundEvents.WARDEN_SONIC_CHARGE, 1.2F, 1.3F);
        Wearer.run(player, (l, p, t) -> {
            if (t % 3 == 0 && t < 28) Fx.ring(l, c, 1.0 + t * 0.2, Fx.dust(color(RingPower.GRAVITY), 1.8F), 26);
            for (LivingEntity e : caught) {
                if (!e.isAlive() || e.level() != l) continue;
                Vec3 m = e.getBoundingBox().getCenter();
                if (t < 28) {
                    if (!isHeavy(e)) Fx.push(e, new Vec3(0.0, t < 16 ? 0.42 : 0.04, 0.0));
                    e.resetFallDistance();
                    if (t % 2 == 0) l.sendParticles(Fx.dust(color(RingPower.GRAVITY), 1.3F), m.x, m.y, m.z, 4, 0.4, 0.5, 0.4, 0.0);
                } else if (t == 28) {
                    if (!isHeavy(e)) Fx.push(e, new Vec3(0.0, -2.4, 0.0));
                } else if (t == 32) {
                    Fx.hurt(l, p, e, 17.0 * strength);
                    e.resetFallDistance();
                    l.sendParticles(ParticleTypes.EXPLOSION, m.x, m.y - e.getBbHeight() * 0.4, m.z, 2, 0.4, 0.1, 0.4, 0.0);
                }
            }
            if (t == 32) Fx.sound(l, c, SoundEvents.GENERIC_EXPLODE.value(), 1.2F, 0.7F);
            return t >= 32;
        });
    }

    // ------------------------------------------------------------------ 8: life

    /** Heals you, your friends and your pets. */
    private static void life(ServerLevel level, ServerPlayer player, double strength) {
        Vec3 c = player.position();
        Fx.sound(level, c, SoundEvents.PLAYER_LEVELUP, 0.8F, 1.6F);
        Fx.ring(level, c, 3.0, Fx.dust(color(RingPower.LIFE), 1.8F), 40);
        Fx.ring(level, c, 8.0, Fx.dust(color(RingPower.LIFE), 1.8F), 80);
        for (LivingEntity e : level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(8.0), e -> e.isAlive() && (e instanceof ServerPlayer || e.isAlliedTo(player)))) {
            e.setHealth((float) Math.min(e.getMaxHealth(), e.getHealth() + 8.0 * strength));
            e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 160, 1));
            if (e == player) e.addEffect(new MobEffectInstance(MobEffects.ABSORPTION, 600, strength > 1.5 ? 2 : 1));
            e.clearFire();
            Vec3 m = e.getBoundingBox().getCenter();
            level.sendParticles(ParticleTypes.HEART, m.x, m.y + 0.5, m.z, 10, 0.5, 0.5, 0.5, 0.1);
        }
    }

    // ------------------------------------------------------------------ 9: space

    /** You are where you look, up to 32 blocks away. */
    private static void space(ServerLevel level, ServerPlayer player) {
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle(), end = Fx.end(level, player, eye, look, 32.0), to = null;
        double most = end.distanceTo(eye);
        for (double d = most; d > 1.5 && to == null; d -= 0.5) { // the last place on the way with enough room
            Vec3 at = eye.add(look.scale(d));
            for (double down : new double[] {0.0, 1.0, -1.0}) {
                Vec3 feet = new Vec3(at.x, Math.floor(at.y - down) + 0.02, at.z);
                if (to == null && Fx.isFree(level, player, feet)) to = feet;
            }
        }
        if (to == null) return;
        blink(level, player.getBoundingBox().getCenter());
        if (player.isPassenger()) player.stopRiding();
        player.teleportTo(to.x, to.y, to.z);
        player.resetFallDistance();
        blink(level, to.add(0.0, 1.0, 0.0));
    }

    private static void blink(ServerLevel level, Vec3 c) {
        level.sendParticles(ParticleTypes.PORTAL, c.x, c.y, c.z, 50, 0.4, 0.8, 0.4, 0.4);
        level.sendParticles(Fx.dust(color(RingPower.SPACE), 1.6F), c.x, c.y, c.z, 30, 0.35, 0.7, 0.35, 0.0);
        Fx.sound(level, c, SoundEvents.ENDERMAN_TELEPORT, 1.0F, 1.1F);
    }

    // ------------------------------------------------------------------ 10: time

    /** For six seconds everybody around you is very slow, also arrows. And you are fast. */
    private static void time(ServerLevel level, ServerPlayer player) {
        Vec3 c = player.position();
        double reach = 16.0;
        Fx.sound(level, c, SoundEvents.BEACON_POWER_SELECT, 1.4F, 0.5F);
        player.addEffect(new MobEffectInstance(MobEffects.SPEED, 120, 2));
        player.addEffect(new MobEffectInstance(MobEffects.HASTE, 120, 1));
        Set<UUID> slow = new HashSet<>();
        Wearer.run(player, (l, p, t) -> {
            if (t % 10 == 0) {
                Fx.ring(l, c, reach, Fx.dust(color(RingPower.TIME), 2.0F), 90);
                double a = -t * 0.105; // the hand of a clock
                Fx.line(l, c.add(0.0, 0.15, 0.0), c.add(Math.cos(a) * 6.0, 0.15, Math.sin(a) * 6.0), ParticleTypes.END_ROD, 0.6, 0.0);
                Fx.sound(l, c, SoundEvents.NOTE_BLOCK_PLING.value(), 1.0F, t % 20 == 0 ? 1.0F : 0.8F);
            }
            if (t % 5 == 0) {
                for (LivingEntity e : Fx.foes(l, p, c, reach)) {
                    e.addEffect(new MobEffectInstance(MobEffects.SLOWNESS, 12, 4));
                    e.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 12, 2));
                    e.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, 12, 0));
                }
            }
            for (Projectile shot : l.getEntitiesOfClass(Projectile.class, new AABB(c, c).inflate(reach), s -> !(s instanceof FlyingRing) && s.getOwner() != p)) {
                if (!slow.add(shot.getUUID())) continue;
                shot.setDeltaMovement(shot.getDeltaMovement().scale(0.12));
                shot.hurtMarked = true;
            }
            return t >= 120;
        });
    }

    // ------------------------------------------------------------------ all ten together

    /** All ten rings rise above you, turn faster and faster, and then hit one place one after the other. */
    private static void allTen(ServerLevel level, ServerPlayer player) {
        FlyingRing.callBack(level, player);
        for (int i = 0; i < RingPower.COUNT; i++) FlyingRing.around(level, player, i, i, RingPower.COUNT, FlyingRing.ABOVE, 34 + i * 2);
        Wearer.shield(player, 60);
        Fx.sound(level, player.position(), SoundEvents.BEACON_ACTIVATE, 1.6F, 0.6F);
        Vec3[] aim = {null};
        Wearer.run(player, (l, p, t) -> {
            Vec3 above = FlyingRing.above(p);
            if (t < 34) {
                double a = t * 0.5;
                for (int i = 0; i < 10; i++) {
                    double b = a + i * Math.PI * 0.2;
                    l.sendParticles(Fx.dust(RingPower.color(i), 1.6F), above.x + Math.cos(b) * 1.7, above.y, above.z + Math.sin(b) * 1.7, 1, 0.0, 0.0, 0.0, 0.0);
                }
                if (t % 8 == 0) Fx.sound(l, above, SoundEvents.AMETHYST_BLOCK_CHIME, 2.0F, 0.6F + t * 0.03F);
                return false;
            }
            if (aim[0] == null) {
                LivingEntity e = Fx.target(l, p, 40.0, 2.0);
                aim[0] = e != null ? e.getBoundingBox().getCenter() : Fx.end(l, p, p.getEyePosition(), p.getLookAngle(), 40.0);
            }
            int n = (t - 34) / 2;
            if (n < 10) {
                if ((t - 34) % 2 != 0) return false;
                double a = n * Math.PI * 0.2 + t * 0.35;
                Vec3 from = above.add(Math.cos(a) * 1.7, 0.0, Math.sin(a) * 1.7);
                Fx.line(l, from, aim[0], Fx.dust(RingPower.color(n), 2.2F), 0.35, 0.02);
                Fx.line(l, from, aim[0], ParticleTypes.END_ROD, 1.2, 0.02);
                l.sendParticles(ParticleTypes.EXPLOSION, aim[0].x, aim[0].y, aim[0].z, 2, 0.6, 0.6, 0.6, 0.0);
                Fx.sound(l, aim[0], SoundEvents.LIGHTNING_BOLT_IMPACT, 1.4F, 0.7F + n * 0.08F);
                for (LivingEntity e : Fx.foes(l, p, aim[0], 3.5)) Fx.hurt(l, p, e, Config.ULTIMATE_DAMAGE.get() * 0.05);
                return false;
            }
            l.sendParticles(ParticleTypes.EXPLOSION_EMITTER, aim[0].x, aim[0].y, aim[0].z, 3, 1.5, 0.5, 1.5, 0.0);
            for (int i = 0; i < 10; i++) l.sendParticles(Fx.dust(RingPower.color(i), 3.0F), aim[0].x, aim[0].y, aim[0].z, 30, 2.5, 1.5, 2.5, 0.0);
            Fx.sound(l, aim[0], SoundEvents.GENERIC_EXPLODE.value(), 3.0F, 0.6F);
            Fx.sound(l, aim[0], SoundEvents.LIGHTNING_BOLT_THUNDER, 2.0F, 1.2F);
            for (LivingEntity e : Fx.foes(l, p, aim[0], 7.0)) {
                double near = 1.0 - e.getBoundingBox().getCenter().distanceTo(aim[0]) / 16.0;
                Fx.hurt(l, p, e, Config.ULTIMATE_DAMAGE.get() * 0.5 * Math.max(0.5, near));
                if (!isHeavy(e)) Fx.push(e, Fx.flat(e.position().subtract(aim[0])).scale(1.4).add(0.0, 0.8, 0.0));
            }
            return true;
        });
    }
}
