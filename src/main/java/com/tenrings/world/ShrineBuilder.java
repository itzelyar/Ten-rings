package com.tenrings.world;

import com.tenrings.TenRings;
import com.tenrings.power.RingPower;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;

import java.util.Arrays;
import java.util.Random;

/** Builds one Ring Shrine: a round floor with eight pillars, a chest in the middle, and a huge ring in the air above it. */
final class ShrineBuilder {
    private ShrineBuilder() {}

    static final int RADIUS = 9;
    private static final int FLAGS = Block.UPDATE_CLIENTS | Block.UPDATE_KNOWN_SHAPE;
    private static final int RING_HEIGHT = 12, TOP = 21;

    /** The colour of the ring, the floor and the pillars. */
    private static String[] blocks(RingPower power) {
        return switch (power) {
            case POWER -> new String[] {"red_concrete", "red_nether_bricks", "polished_blackstone_bricks"};
            case MOVEMENT -> new String[] {"cyan_concrete", "prismarine_bricks", "dark_prismarine"};
            case FIRE -> new String[] {"orange_concrete", "cut_red_sandstone", "nether_bricks"};
            case ICE -> new String[] {"light_blue_concrete", "snow_block", "packed_ice"};
            case LIGHTNING -> new String[] {"yellow_concrete", "smooth_sandstone", "cut_sandstone"};
            case PROTECTION -> new String[] {"blue_concrete", "deepslate_bricks", "polished_deepslate"};
            case GRAVITY -> new String[] {"purple_concrete", "purpur_block", "purpur_pillar"};
            case LIFE -> new String[] {"lime_concrete", "moss_block", "mossy_stone_bricks"};
            case SPACE -> new String[] {"magenta_concrete", "end_stone_bricks", "obsidian"};
            case TIME -> new String[] {"white_concrete", "smooth_quartz", "quartz_pillar"};
        };
    }

    private static BlockState block(String name) {
        return BuiltInRegistries.BLOCK.getValue(Identifier.withDefaultNamespace(name)).defaultBlockState();
    }

    /** Returns how high the chest is. */
    static int build(ServerLevel level, int x, int z, RingPower power) {
        String[] names = blocks(power);
        BlockState color = block(names[0]), floor = block(names[1]), pillar = block(names[2]);
        BlockState gold = block("yellow_terracotta"), light = block("sea_lantern"), under = block("stone_bricks"), air = Blocks.AIR.defaultBlockState();
        Random random = new Random(x * 341873128712L + z * 132897987541L);
        int y = ground(level, x, z);
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();

        for (int dx = -RADIUS; dx <= RADIUS; dx++) {
            for (int dz = -RADIUS; dz <= RADIUS; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > RADIUS + 0.4) continue;
                for (int dy = TOP; dy >= 0; dy--) { // trees and hills
                    pos.set(x + dx, y + dy, z + dz);
                    if (!level.getBlockState(pos).isAir()) level.setBlock(pos, air, FLAGS);
                }
                // the floor, with a ring in the colour of the stone
                level.setBlock(pos.set(x + dx, y - 1, z + dz), d > 8.5 || d > 5.4 && d < 6.4 ? color : floor, FLAGS);
                for (int dy = 2; dy < 40; dy++) { // no holes below it
                    pos.set(x + dx, y - dy, z + dz);
                    BlockState there = level.getBlockState(pos);
                    if (dy > 2 && there.isCollisionShapeFullBlock(level, pos)) break;
                    level.setBlock(pos, under, FLAGS);
                }
                // two steps up to the chest
                if (d <= 3.6) level.setBlock(pos.set(x + dx, y, z + dz), d > 2.7 ? color : floor, FLAGS);
                if (d <= 1.6) level.setBlock(pos.set(x + dx, y + 1, z + dz), dx == 0 && dz == 0 ? light : pillar, FLAGS);
            }
        }
        for (int i = 0; i < 8; i++) {
            double a = Math.PI * (i + 0.5) / 4.0;
            int px = x + (int) Math.round(Math.cos(a) * 7.6), pz = z + (int) Math.round(Math.sin(a) * 7.6), high = 3 + random.nextInt(3); // some are broken
            for (int dy = 0; dy < high; dy++) level.setBlock(pos.set(px, y + dy, pz), pillar, FLAGS);
            level.setBlock(pos.set(px, y + high, pz), high == 5 ? light : color, FLAGS);
        }
        // the huge ring: gold outside, the colour inside, with lights. It hangs in the air above the chest
        for (int dx = -8; dx <= 8; dx++) {
            for (int dy = -8; dy <= 8; dy++) {
                double d = Math.sqrt(dx * dx + dy * dy);
                if (d < 5.0 || d > 7.4) continue;
                boolean outside = d > 6.4;
                int part = (int) Math.floorMod(Math.round(Math.atan2(dy, dx) / (Math.PI / 4.0) * 100.0), 100L); // 0 = one of the eight lights
                for (int dz = 0; dz <= (outside ? 0 : 1); dz++) {
                    level.setBlock(pos.set(x + dx, y + RING_HEIGHT + dy, z + dz), outside ? gold : part < 9 || part > 91 ? light : color, FLAGS);
                }
            }
        }
        BlockPos chest = new BlockPos(x, y + 2, z);
        level.setBlock(chest, Blocks.CHEST.defaultBlockState(), Block.UPDATE_ALL);
        if (level.getBlockEntity(chest) instanceof Container inside) { // the stone, always, and what you need for its ring
            inside.setItem(13, new ItemStack(TenRings.STONES.get(power).get()));
            inside.setItem(11, new ItemStack(Items.GOLD_INGOT, 4));
            inside.setItem(15, new ItemStack(Items.IRON_INGOT, 4));
        }
        return y + 2;
    }

    /** The height that most of the ground has here. Trees count as ground for some places, so take the one in the middle. */
    static int ground(ServerLevel level, int x, int z) {
        int[] heights = new int[49];
        for (int i = 0; i < 49; i++) heights[i] = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x + (i % 7 - 3) * 3, z + (i / 7 - 3) * 3);
        Arrays.sort(heights);
        return Math.max(heights[22], level.getSeaLevel() + 1);
    }
}
