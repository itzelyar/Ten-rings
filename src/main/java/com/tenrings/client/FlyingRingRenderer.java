package com.tenrings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tenrings.TenRings;
import com.tenrings.entity.FlyingRing;
import com.tenrings.power.RingPower;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.state.level.CameraRenderState;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.LightCoordsUtil;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/** One ring in the air: eight pieces in a circle, turning fast. */
public class FlyingRingRenderer extends EntityRenderer<FlyingRing, FlyingRingRenderer.State> {
    private static final Identifier[] TEXTURE = new Identifier[RingPower.COUNT], GLOW = new Identifier[RingPower.COUNT],
            BIG = new Identifier[RingPower.COUNT], BIG_GLOW = new Identifier[RingPower.COUNT];
    static {
        for (RingPower power : RingPower.values()) {
            TEXTURE[power.ordinal()] = TenRings.id("textures/entity/ring_" + power.id() + ".png");
            GLOW[power.ordinal()] = TenRings.id("textures/entity/ring_" + power.id() + "_glow.png");
            BIG[power.ordinal()] = TenRings.id("textures/entity/big_" + power.id() + ".png");
            BIG_GLOW[power.ordinal()] = TenRings.id("textures/entity/big_" + power.id() + "_glow.png");
        }
    }

    public static class State extends EntityRenderState {
        public int ring, mode;
        public float tilt, radius;
        public Vec3 hole;
    }

    public static class RingModel extends EntityModel<State> {
        public static final ModelLayerLocation LAYER = new ModelLayerLocation(TenRings.id("flying_ring"), "main");

        public RingModel(ModelPart root) { super(root); }

        /** The middle of the ring is zero, and it is 12 pixels wide. */
        public static LayerDefinition createBodyLayer() {
            MeshDefinition mesh = new MeshDefinition();
            for (int i = 0; i < 8; i++) {
                float angle = i * Mth.TWO_PI / 8.0F;
                mesh.getRoot().addOrReplaceChild("piece" + i, CubeListBuilder.create().texOffs(0, 0).addBox(-2.5F, -1.0F, -6.0F, 5.0F, 2.0F, 1.5F),
                        PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, angle, 0.0F));
            }
            return LayerDefinition.create(mesh, 16, 16);
        }

        public static final ModelLayerLocation BIG_LAYER = new ModelLayerLocation(TenRings.id("big_ring"), "main");

        /** For powers that need a big ring: 24 pieces, 6 blocks wide and thinner. */
        public static LayerDefinition createBigLayer() {
            MeshDefinition mesh = new MeshDefinition();
            for (int i = 0; i < 24; i++) {
                mesh.getRoot().addOrReplaceChild("piece" + i, CubeListBuilder.create().texOffs(0, 0).addBox(-6.4F, -2.0F, -48.0F, 12.8F, 4.0F, 4.0F),
                        PartPose.offsetAndRotation(0.0F, 0.0F, 0.0F, 0.0F, i * Mth.TWO_PI / 24.0F, 0.0F));
            }
            return LayerDefinition.create(mesh, 64, 64);
        }
    }

    private final RingModel model, big;

    public FlyingRingRenderer(EntityRendererProvider.Context context) {
        super(context);
        this.model = new RingModel(context.bakeLayer(RingModel.LAYER));
        this.big = new RingModel(context.bakeLayer(RingModel.BIG_LAYER));
        this.shadowRadius = 0.0F;
    }

    @Override
    public State createRenderState() {
        return new State();
    }

    @Override
    public void extractRenderState(FlyingRing ring, State state, float partialTick) {
        super.extractRenderState(ring, state, partialTick);
        state.ring = ring.getRing();
        state.mode = ring.getMode();
        state.radius = ring.radius(ring.tickCount + partialTick);
        state.hole = ring.hole();
        state.tilt = ring.getId() * 47.0F % 360.0F;
    }

    @Override
    public void submit(State state, PoseStack poseStack, SubmitNodeCollector collector, CameraRenderState camera) {
        if ((state.mode == FlyingRing.THROWN || state.mode == FlyingRing.RETURN || state.mode == FlyingRing.ZAP) && state.distanceToCameraSq < 3.0) return; // it is back at your hand: don't cover the whole screen
        if (state.radius < 0.02F) return;
        poseStack.pushPose();
        boolean cast = state.mode >= FlyingRing.PUNCH, large = cast && state.mode != FlyingRing.GUN && state.mode != FlyingRing.ZAP;
        if (!cast) poseStack.translate(0.0F, 0.1F, 0.0F);
        if (state.hole == null) { // it wobbles
            poseStack.mulPose(Axis.YP.rotationDegrees(state.tilt));
            poseStack.mulPose(Axis.XP.rotationDegrees(state.mode == FlyingRing.THROWN ? 22.0F : 65.0F));
        } else if (state.hole.y < 0.99) { // the hole looks there
            Vec3 h = state.hole;
            poseStack.mulPose(Axis.YP.rotation((float) Math.atan2(h.x, h.z)));
            poseStack.mulPose(Axis.XP.rotation(Mth.HALF_PI - (float) Math.asin(Mth.clamp(h.y, -1.0, 1.0))));
        }
        poseStack.mulPose(Axis.YP.rotationDegrees(state.ageInTicks * (large ? 7.0F : 34.0F)));
        float size = state.radius / (large ? 3.0F : 0.375F);
        if (cast) poseStack.scale(size, large ? Math.clamp(size, 0.5F, 1.6F) : size, size);
        RingModel own = large ? this.big : this.model;
        collector.submitModel(own, state, poseStack, RenderTypes.entityTranslucent((large ? BIG : TEXTURE)[state.ring]), state.lightCoords, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
        collector.order(1).submitModel(own, state, poseStack, RenderTypes.eyes((large ? BIG_GLOW : GLOW)[state.ring]), LightCoordsUtil.FULL_BRIGHT, OverlayTexture.NO_OVERLAY, state.outlineColor, null);
        poseStack.popPose();
        super.submit(state, poseStack, collector, camera);
    }

    /** Big rings are still there when their middle isn't on the screen. */
    @Override
    protected boolean affectedByCulling(FlyingRing ring) {
        return ring.getMode() < FlyingRing.PUNCH;
    }
}
