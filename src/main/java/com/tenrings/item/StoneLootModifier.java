package com.tenrings.item;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import com.tenrings.Config;
import com.tenrings.TenRings;
import com.tenrings.power.RingPower;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootContext;
import net.minecraft.world.level.storage.loot.LootTable;
import net.minecraft.world.level.storage.loot.predicates.LootItemCondition;
import net.minecraftforge.common.loot.IGlobalLootModifier;
import net.minecraftforge.common.loot.LootModifier;

import java.util.Map;

/** Puts the Magic Stones into the chests of the world. Every stone has its own place, and every other chest has a tiny chance. */
public class StoneLootModifier extends LootModifier {
    public static final MapCodec<StoneLootModifier> CODEC = RecordCodecBuilder.mapCodec(instance -> codecStart(instance).apply(instance, StoneLootModifier::new));

    private record Place(RingPower power, double chance) {}

    /** Places with only one chest have a high chance, places with many chests a low one. */
    private static final Map<String, Place> PLACES = Map.ofEntries(
            Map.entry("chests/bastion_treasure", new Place(RingPower.POWER, 0.8)),
            Map.entry("chests/bastion_other", new Place(RingPower.POWER, 0.15)),
            Map.entry("chests/trial_chambers/reward", new Place(RingPower.MOVEMENT, 0.3)),
            Map.entry("chests/trial_chambers/reward_ominous", new Place(RingPower.MOVEMENT, 0.6)),
            Map.entry("chests/nether_bridge", new Place(RingPower.FIRE, 0.35)),
            Map.entry("chests/igloo_chest", new Place(RingPower.ICE, 1.0)),
            Map.entry("chests/village/village_snowy_house", new Place(RingPower.ICE, 0.2)),
            Map.entry("chests/pillager_outpost", new Place(RingPower.LIGHTNING, 0.7)),
            Map.entry("chests/stronghold_corridor", new Place(RingPower.PROTECTION, 0.35)),
            Map.entry("chests/stronghold_crossing", new Place(RingPower.PROTECTION, 0.35)),
            Map.entry("chests/stronghold_library", new Place(RingPower.PROTECTION, 0.6)),
            Map.entry("chests/end_city_treasure", new Place(RingPower.GRAVITY, 0.25)),
            Map.entry("chests/jungle_temple", new Place(RingPower.LIFE, 0.6)),
            Map.entry("chests/woodland_mansion", new Place(RingPower.LIFE, 0.25)),
            Map.entry("chests/ruined_portal", new Place(RingPower.SPACE, 0.25)),
            Map.entry("chests/ancient_city", new Place(RingPower.TIME, 0.2)));
    private static final double ANYWHERE = 0.02;

    public StoneLootModifier(LootItemCondition[] conditions) {
        super(conditions);
    }

    @Override
    protected ObjectArrayList<ItemStack> doApply(LootTable table, ObjectArrayList<ItemStack> loot, LootContext context) {
        Identifier id = context.getQueriedLootTableId();
        if (id == null || !id.getPath().startsWith("chests/")) return loot;
        Place place = id.getNamespace().equals("minecraft") ? PLACES.get(id.getPath()) : null;
        double factor = Config.STONE_CHANCE.get();
        if (place != null) {
            if (context.getRandom().nextDouble() < place.chance * factor) loot.add(new ItemStack(TenRings.STONES.get(place.power).get()));
        } else if (context.getRandom().nextDouble() < ANYWHERE * factor) {
            RingPower any = RingPower.values()[context.getRandom().nextInt(RingPower.COUNT)];
            loot.add(new ItemStack(TenRings.STONES.get(any).get()));
        }
        return loot;
    }

    @Override
    public MapCodec<? extends IGlobalLootModifier> codec() {
        return CODEC;
    }
}
