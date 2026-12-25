package com.tenrings.power;

import com.tenrings.Config;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.List;

/** Small helpers: particles, sounds, and who may be hurt. */
public final class Fx {
    private Fx() {}

    public static DustParticleOptions dust(int color, float size) { return new DustParticleOptions(color, size); }

    public static Vec3 flat(Vec3 v) {
        Vec3 flat = new Vec3(v.x, 0.0, v.z);
        return flat.length() < 1.0E-4 ? Vec3.ZERO : flat.normalize();
    }

    static void ring(ServerLevel level, Vec3 c, double radius, ParticleOptions type, int count) {
        for (int i = 0; i < count; i++) {
            double a = Math.PI * 2.0 * i / count;
            level.sendParticles(type, c.x + Math.cos(a) * radius, c.y + 0.15, c.z + Math.sin(a) * radius, 1, 0.0, 0.0, 0.0, 0.0);
        }
    }

    static void line(ServerLevel level, Vec3 from, Vec3 to, ParticleOptions type, double step, double wild) {
        Vec3 way = to.subtract(from);
        int count = Math.max(1, (int) (way.length() / step));
        for (int i = 0; i <= count; i++) {
            Vec3 p = from.add(way.scale(i / (double) count));
            level.sendParticles(type, p.x, p.y, p.z, 1, wild, wild, wild, 0.0);
        }
    }

    public static void sound(ServerLevel level, Vec3 at, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, at.x, at.y, at.z, sound, SoundSource.PLAYERS, volume, pitch);
    }

    /** Never you, your pets, your team, or players when PvP is off. */
    public static boolean mayHurt(Player player, Entity e) {
        if (!(e instanceof LivingEntity) || !e.isAlive() || e == player || e instanceof ArmorStand) return false;
        if (e instanceof Player other) return !other.isSpectator() && !other.isCreative() && player.canHarmPlayer(other);
        return !e.isAlliedTo(player);
    }

    static List<LivingEntity> foes(ServerLevel level, ServerPlayer player, Vec3 c, double radius) {
        return level.getEntitiesOfClass(LivingEntity.class, new AABB(c, c).inflate(radius), e -> mayHurt(player, e) && e.getBoundingBox().getCenter().distanceTo(c) <= radius + e.getBbWidth() * 0.5);
    }

    public static boolean hurt(ServerLevel level, ServerPlayer player, LivingEntity e, double damage) {
        e.invulnerableTime = 0; // ten rings hit at the same time, and each of them counts
        return e.hurtServer(level, level.damageSources().playerAttack(player), (float) (damage * Config.POWER_DAMAGE.get()));
    }

    static void push(LivingEntity e, Vec3 speed) {
        e.setDeltaMovement(speed);
        e.hurtMarked = true;
    }

    /** Where this line ends: at a block or after so many blocks. */
    public static Vec3 end(ServerLevel level, Player player, Vec3 from, Vec3 look, double range) {
        HitResult hit = level.clip(new ClipContext(from, from.add(look.scale(range)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        return hit.getType() == HitResult.Type.MISS ? from.add(look.scale(range)) : hit.getLocation().subtract(look.scale(0.2));
    }

    /** The first enemy on this line, or null. */
    static LivingEntity target(ServerLevel level, ServerPlayer player, double range, double wide) {
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        double most = end(level, player, eye, look, range).distanceTo(eye) + 0.5;
        LivingEntity best = null;
        double bestScore = Double.MAX_VALUE;
        for (LivingEntity e : foes(level, player, eye, range)) {
            Vec3 way = e.getBoundingBox().getCenter().subtract(eye);
            double along = way.dot(look), off = way.subtract(look.scale(along)).length() - e.getBbWidth() * 0.5;
            if (along < 0.0 || along > most + e.getBbWidth() || off > wide + along * 0.12) continue;
            double score = along + Math.max(0.0, off) * 4.0;
            if (score < bestScore) {
                bestScore = score;
                best = e;
            }
        }
        return best;
    }

    static boolean isFree(ServerLevel level, Player player, Vec3 at) {
        BlockPos feet = BlockPos.containing(at);
        return level.getBlockState(feet).getCollisionShape(level, feet).isEmpty() && level.getBlockState(feet.above()).getCollisionShape(level, feet.above()).isEmpty();
    }
}
