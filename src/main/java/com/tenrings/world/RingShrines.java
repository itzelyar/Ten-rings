package com.tenrings.world;

import com.mojang.serialization.Codec;
import com.tenrings.Config;
import com.tenrings.TenRings;
import com.tenrings.power.RingPower;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraft.world.level.saveddata.SavedDataType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Random;

/**
 * The ten Ring Shrines of a world, one for each Magic Stone, all of them in an area of 2000 x 2000 blocks around the spawn.
 * There are no other Magic Stones, so there is only one of every ring.
 *
 * The world decides where they are, and each one is built when a player comes near for the first time.
 * So they are also in worlds that are older than this mod. Places where players have lived are left alone.
 */
public final class RingShrines extends SavedData {
    /** One shrine. The area has 4 x 3 fields, and every shrine has its own field. */
    public static final class Shrine {
        public final RingPower power;
        final int field;
        int attempt; // which place in the field: the next one when somebody lives here
        public int x, y, z;
        public boolean built;

        Shrine(RingPower power, int field) {
            this.power = power;
            this.field = field;
        }
    }

    private static final int COLUMNS = 4, ROWS = 3, NUMBERS = 7;
    /** This long (in ticks) somebody may have been around a place before we think that he lives there: 5 minutes. */
    private static final long LIVED = 20 * 60 * 5;
    private static final int GIVE_UP = 150;

    private static final Codec<RingShrines> CODEC = Codec.INT.listOf().xmap(RingShrines::new, RingShrines::numbers);
    private static final SavedDataType<RingShrines> TYPE = new SavedDataType<>(TenRings.id("ring_shrines"), RingShrines::new, CODEC, null);

    private final List<Shrine> shrines = new ArrayList<>();
    private int centerX, centerZ, area;

    private RingShrines() {}

    private RingShrines(List<Integer> n) {
        if (n.size() < 3) return;
        this.centerX = n.get(0);
        this.centerZ = n.get(1);
        this.area = n.get(2);
        for (int i = 3; i + NUMBERS <= n.size(); i += NUMBERS) {
            Shrine shrine = new Shrine(RingPower.values()[Math.floorMod(n.get(i), RingPower.COUNT)], n.get(i + 1));
            shrine.attempt = n.get(i + 2);
            shrine.x = n.get(i + 3);
            shrine.y = n.get(i + 4);
            shrine.z = n.get(i + 5);
            shrine.built = n.get(i + 6) != 0;
            this.shrines.add(shrine);
        }
    }

    private List<Integer> numbers() {
        List<Integer> n = new ArrayList<>(List.of(this.centerX, this.centerZ, this.area));
        for (Shrine s : this.shrines) Collections.addAll(n, s.power.ordinal(), s.field, s.attempt, s.x, s.y, s.z, s.built ? 1 : 0);
        return n;
    }

    public static RingShrines get(ServerLevel overworld) {
        RingShrines shrines = overworld.getDataStorage().computeIfAbsent(TYPE);
        if (shrines.shrines.isEmpty()) shrines.choose(overworld);
        else if (shrines.area != Config.SHRINE_AREA.get()) shrines.resize(overworld);
        return shrines;
    }

    public List<Shrine> all() { return Collections.unmodifiableList(this.shrines); }

    // ------------------------------------------------------------------ where

    private void choose(ServerLevel level) {
        BlockPos spawn = level.getRespawnData().pos();
        this.centerX = spawn.getX();
        this.centerZ = spawn.getZ();
        this.area = Config.SHRINE_AREA.get();
        List<Integer> fields = new ArrayList<>();
        for (int i = 0; i < COLUMNS * ROWS; i++) fields.add(i);
        Collections.shuffle(fields, new Random(level.getSeed() * 31L + 1010L));
        for (RingPower power : RingPower.values()) {
            Shrine shrine = new Shrine(power, fields.get(power.ordinal()));
            this.move(level, shrine);
            this.shrines.add(shrine);
        }
        this.setDirty();
    }

    /** The area in the config is another one now (version 1.4.0 had 1000 x 1000). Only shrines that nobody has seen yet get a new place. */
    private void resize(ServerLevel level) {
        this.area = Config.SHRINE_AREA.get();
        for (Shrine shrine : this.shrines) {
            if (shrine.built) continue;
            shrine.attempt = 0;
            this.move(level, shrine);
        }
        this.setDirty();
    }

    /** Looks for the next good place in the field of this shrine: dry and flat. The world doesn't have to be loaded for that. */
    private void move(ServerLevel level, Shrine shrine) {
        ChunkGenerator generator = level.getChunkSource().getGenerator();
        double wide = this.area / (double) COLUMNS, deep = this.area / (double) ROWS;
        int edge = ShrineBuilder.RADIUS + 4;
        for (int tries = 0; ; tries++) {
            Random random = new Random(level.getSeed() * 7919L + shrine.field * 104729L + ++shrine.attempt * 1299709L);
            random.nextInt();
            double left = -this.area / 2.0 + shrine.field % COLUMNS * wide, top = -this.area / 2.0 + shrine.field / COLUMNS * deep;
            shrine.x = this.centerX + (int) Math.round(left + edge + random.nextDouble() * (wide - 2 * edge));
            shrine.z = this.centerZ + (int) Math.round(top + edge + random.nextDouble() * (deep - 2 * edge));
            if (Math.abs(shrine.x - this.centerX) < 40 && Math.abs(shrine.z - this.centerZ) < 40) continue; // not on top of the spawn
            int low = Integer.MAX_VALUE, high = Integer.MIN_VALUE;
            for (int[] d : new int[][] {{0, 0}, {-7, -7}, {7, -7}, {-7, 7}, {7, 7}}) {
                int y = generator.getBaseHeight(shrine.x + d[0], shrine.z + d[1], Heightmap.Types.OCEAN_FLOOR_WG, level, level.getChunkSource().randomState());
                low = Math.min(low, y);
                high = Math.max(high, y);
            }
            shrine.y = high;
            boolean dry = low >= level.getSeaLevel();
            if (dry && high - low <= 3 || dry && tries > 40 && high - low <= 7 || tries > 80) return; // a field can also be all water: then it stands in the sea
        }
    }

    // ------------------------------------------------------------------ when

    /** Every second for each player in the overworld. */
    public static void tick(ServerLevel level, ServerPlayer player) {
        RingShrines shrines = get(level);
        for (Shrine shrine : shrines.shrines) {
            if (shrine.built || Math.abs(shrine.x - player.getX()) > 220.0 || Math.abs(shrine.z - player.getZ()) > 220.0) continue;
            int far = ShrineBuilder.RADIUS + 2;
            boolean lived = false, ready = true;
            for (int cx = shrine.x - far >> 4; cx <= shrine.x + far >> 4 && ready; cx++) {
                for (int cz = shrine.z - far >> 4; cz <= shrine.z + far >> 4 && ready; cz++) {
                    LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
                    if (chunk == null) ready = false;
                    else lived |= chunk.getInhabitedTime() > LIVED;
                }
            }
            if (!ready) continue;
            if (shrine.attempt < GIVE_UP && (lived || isTaken(level, shrine))) {
                shrines.move(level, shrine);
            } else {
                boolean somebody = false;
                for (ServerPlayer p : level.players()) somebody |= Math.abs(p.getX() - shrine.x) < far + 1 && Math.abs(p.getZ() - shrine.z) < far + 1;
                if (somebody) continue; // nobody should be inside of a wall
                shrine.y = ShrineBuilder.build(level, shrine.x, shrine.z, shrine.power);
                shrine.built = true;
                TenRings.LOGGER.info("Built the shrine of {} at {} {} {}", shrine.power.id(), shrine.x, shrine.y, shrine.z);
            }
            shrines.setDirty();
            return; // one after the other
        }
    }

    /** Is there a village or something else? What is deep below the ground, like a mineshaft, doesn't matter. */
    private static boolean isTaken(ServerLevel level, Shrine shrine) {
        int r = ShrineBuilder.RADIUS + 2, bottom = ShrineBuilder.ground(level, shrine.x, shrine.z) - 5;
        for (int cx = shrine.x - r >> 4; cx <= shrine.x + r >> 4; cx++) {
            for (int cz = shrine.z - r >> 4; cz <= shrine.z + r >> 4; cz++) {
                for (StructureStart start : level.structureManager().startsForStructure(new ChunkPos(cx, cz), structure -> true)) {
                    BoundingBox box = start.getBoundingBox();
                    if (start.isValid() && box.maxY() >= bottom && box.intersects(shrine.x - r, shrine.z - r, shrine.x + r, shrine.z + r)) return true;
                }
            }
        }
        return false;
    }

    public static boolean isRightWorld(ServerLevel level) { return level.dimension() == Level.OVERWORLD && Config.SHRINES.get(); }
}
