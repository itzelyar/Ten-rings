package com.tenrings;

import com.mojang.logging.LogUtils;
import com.tenrings.entity.FlyingRing;
import com.tenrings.item.MagicStoneItem;
import com.tenrings.item.RingAnvil;
import com.tenrings.item.RingReturn;
import com.tenrings.item.RingsItem;
import com.tenrings.network.Network;
import com.tenrings.power.RingPower;
import com.tenrings.power.Wearer;
import com.tenrings.world.RingShrines;
import com.tenrings.world.ShrineCommand;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Rarity;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingHurtEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;
import net.minecraftforge.fml.event.lifecycle.FMLCommonSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;
import org.slf4j.Logger;

import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/** Ten Magic Stones, ten rings, and one anvil to put all of them together. */
@Mod(TenRings.MODID)
public final class TenRings {
    public static final String MODID = "tenrings";
    public static final Logger LOGGER = LogUtils.getLogger();

    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, MODID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, MODID);

    /** You find them in the ten Ring Shrines, one in each. */
    public static final Map<RingPower, RegistryObject<Item>> STONES = new EnumMap<>(RingPower.class);
    /** One ring with one power. */
    public static final Map<RingPower, RegistryObject<Item>> RINGS = new EnumMap<>(RingPower.class);
    static {
        for (RingPower power : RingPower.values()) {
            String stone = "magic_stone_of_" + power.id(), ring = "ring_of_" + power.id();
            STONES.put(power, ITEMS.register(stone, () -> new MagicStoneItem(power,
                    new Item.Properties().setId(ITEMS.key(stone)).fireResistant().rarity(Rarity.RARE))));
            RINGS.put(power, ITEMS.register(ring, () -> new RingsItem(power,
                    new Item.Properties().setId(ITEMS.key(ring)).stacksTo(1).fireResistant().rarity(Rarity.RARE))));
        }
    }

    /** Two or more rings, put together in an anvil. Without any data (creative menu) it is all ten. */
    public static final RegistryObject<Item> RING_SET = ITEMS.register("rings",
            () -> new RingsItem(null, new Item.Properties().setId(ITEMS.key("rings")).stacksTo(1).fireResistant().rarity(Rarity.EPIC)));

    /** One ring in the air: thrown, turning around you, or doing its power. */
    public static final RegistryObject<EntityType<FlyingRing>> FLYING_RING = ENTITIES.register("flying_ring",
            () -> EntityType.Builder.<FlyingRing>of(FlyingRing::new, MobCategory.MISC)
                    .sized(0.6F, 0.25F)
                    .fireImmune()
                    .noSave()
                    .clientTrackingRange(8)
                    .updateInterval(2)
                    .build(ENTITIES.key("flying_ring")));

    public TenRings(FMLJavaModLoadingContext context) {
        var modBusGroup = context.getModBusGroup();
        ITEMS.register(modBusGroup);
        ENTITIES.register(modBusGroup);
        context.registerConfig(ModConfig.Type.COMMON, Config.SPEC);

        FMLCommonSetupEvent.getBus(modBusGroup).addListener(event -> Network.init());
        BuildCreativeModeTabContentsEvent.BUS.addListener(TenRings::addCreative);
        TickEvent.PlayerTickEvent.Post.BUS.addListener(event -> {
            if (!(event.player() instanceof ServerPlayer player)) return;
            Wearer.tick(player);
            RingReturn.tick(player);
            if (player.tickCount % 20 == 0 && RingShrines.isRightWorld(player.level())) RingShrines.tick(player.level(), player);
        });
        LivingHurtEvent.BUS.addListener((Consumer<LivingHurtEvent>) Wearer::onHurt);
        PlayerEvent.PlayerLoggedOutEvent.BUS.addListener(event -> {
            if (event.getEntity() instanceof ServerPlayer player) Wearer.forget(player);
        });
        RingAnvil.register();
        RingReturn.register();
        RegisterCommandsEvent.BUS.addListener(ShrineCommand::register);
    }

    public static Identifier id(String path) {
        return Identifier.fromNamespaceAndPath(MODID, path);
    }

    private static void addCreative(BuildCreativeModeTabContentsEvent event) {
        if (event.getTabKey() != CreativeModeTabs.COMBAT) return;
        event.accept(RING_SET);
        for (RingPower power : RingPower.values()) event.accept(RINGS.get(power));
        for (RingPower power : RingPower.values()) event.accept(STONES.get(power));
    }
}
