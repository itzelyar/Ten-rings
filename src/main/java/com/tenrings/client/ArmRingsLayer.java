package com.tenrings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.tenrings.TenRings;
import com.tenrings.entity.FlyingRing;
import com.tenrings.item.RingsItem;
import com.tenrings.power.RingPower;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.world.entity.player.Player;

/** Draws the rings on the arms of every player who holds them: even ones on the right arm, odd ones on the left. */
public class ArmRingsLayer extends RenderLayer<AvatarRenderState, PlayerModel> {
    private static final Identifier TEXTURE = TenRings.id("textures/entity/arm_rings.png");
    private static final Identifier GLOW = TenRings.id("textures/entity/arm_rings_glow.png");
    private static final int RIGHT = 0b0101010101, LEFT = 0b1010101010;

    private final ArmRingsModel model;

    public ArmRingsLayer(RenderLayerParent<AvatarRenderState, PlayerModel> parent, ArmRingsModel model) {
        super(parent);
        this.model = model;
    }

    @Override
    public void submit(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, float yRot, float xRot) {
        if (state.isInvisible || Minecraft.getInstance().level == null) return;
        if (!(Minecraft.getInstance().level.getEntity(state.id) instanceof Player player)) return;
        int rings = RingsItem.rings(RingsItem.held(player));
        for (int i = 0; i < RingPower.COUNT; i++) {
            if (FlyingRing.isInTheAir(player, i)) rings &= ~(1 << i);
        }
        if (rings == 0) return;
        PlayerModel body = this.getParentModel();
        body.setupAnim(state);
        this.arm(poseStack, collector, light, state, body.rightArm, rings & RIGHT);
        this.arm(poseStack, collector, light, state, body.leftArm, rings & LEFT);
    }

    private void arm(PoseStack poseStack, SubmitNodeCollector collector, int light, AvatarRenderState state, ModelPart arm, int rings) {
        if (rings == 0) return;
        poseStack.pushPose();
        arm.translateAndRotate(poseStack);
        draw(this.model, rings, poseStack, collector, light, state.outlineColor);
        poseStack.popPose();
    }

    /** rings = one bit for each ring. The place has to be the arm already. */
    static void draw(ArmRingsModel model, int rings, PoseStack poseStack, SubmitNodeCollector collector, int light, int outline) {
        ArmRingsModel.State own = new ArmRingsModel.State();
        own.rings = rings;
        collector.submitModel(model, own, poseStack, RenderTypes.entityTranslucent(TEXTURE), light, OverlayTexture.NO_OVERLAY, outline, null);
        collector.order(1).submitModel(model, own, poseStack, RenderTypes.eyes(GLOW), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, outline, null);
    }
}
