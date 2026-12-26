package com.tenrings.client;

import com.tenrings.TenRings;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.EntityRenderersEvent;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Models and renderers. */
@Mod.EventBusSubscriber(modid = TenRings.MODID, value = Dist.CLIENT)
public final class ClientEvents {
    private ClientEvents() {}

    @SubscribeEvent
    public static void onRegisterLayers(EntityRenderersEvent.RegisterLayerDefinitions event) {
        event.registerLayerDefinition(ArmRingsModel.LAYER, ArmRingsModel::createWide);
        event.registerLayerDefinition(ArmRingsModel.SLIM, ArmRingsModel::createSlim);
        event.registerLayerDefinition(FlyingRingRenderer.RingModel.LAYER, FlyingRingRenderer.RingModel::createBodyLayer);
        event.registerLayerDefinition(FlyingRingRenderer.RingModel.BIG_LAYER, FlyingRingRenderer.RingModel::createBigLayer);
    }

    @SubscribeEvent
    public static void onRegisterRenderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerEntityRenderer(TenRings.FLYING_RING.get(), FlyingRingRenderer::new);
    }

    /** Puts the rings on the arms of the normal and of the slim player model. */
    @SubscribeEvent
    public static void onAddLayers(EntityRenderersEvent.AddLayers event) {
        FirstPersonArm.setModels(new ArmRingsModel(event.getEntityModels().bakeLayer(ArmRingsModel.LAYER)), new ArmRingsModel(event.getEntityModels().bakeLayer(ArmRingsModel.SLIM)));
        for (PlayerModelType type : event.getModelTypes()) {
            AvatarRenderer<AbstractClientPlayer> renderer = event.getPlayerRenderer(type);
            if (renderer == null) continue;
            var layer = type == PlayerModelType.SLIM ? ArmRingsModel.SLIM : ArmRingsModel.LAYER;
            renderer.addLayer(new ArmRingsLayer(renderer, new ArmRingsModel(event.getEntityModels().bakeLayer(layer))));
        }
    }
}
