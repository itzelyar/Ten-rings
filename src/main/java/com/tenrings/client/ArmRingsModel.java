package com.tenrings.client;

import com.tenrings.TenRings;
import com.tenrings.power.RingPower;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.geom.ModelLayerLocation;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.renderer.entity.state.EntityRenderState;

/** The rings around one arm: five of them, one above the other. Zero is where the arm starts, the same as in the player model. */
public class ArmRingsModel extends EntityModel<ArmRingsModel.State> {
    public static final ModelLayerLocation LAYER = new ModelLayerLocation(TenRings.id("arm_rings"), "main");
    public static final ModelLayerLocation SLIM = new ModelLayerLocation(TenRings.id("arm_rings_slim"), "main");

    /** From one ring to the next one. */
    static final float GAP = 1.9F;

    public static class State extends EntityRenderState {
        /** One bit for each ring that is on this arm right now. */
        public int rings;
    }

    private final ModelPart[] parts = new ModelPart[RingPower.COUNT];

    public ArmRingsModel(ModelPart root) {
        super(root);
        for (int i = 0; i < this.parts.length; i++) this.parts[i] = root.getChild("ring" + i);
    }

    public static LayerDefinition createWide() { return create(4); }

    public static LayerDefinition createSlim() { return create(3); }

    private static LayerDefinition create(int arm) {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        for (int i = 0; i < RingPower.COUNT; i++) {
            boolean right = i % 2 == 0;
            float x = right ? 1.0F - arm : -1.0F, y = 8.2F - i / 2 * GAP; // the first one is next to the hand
            root.addOrReplaceChild("ring" + i, CubeListBuilder.create().texOffs(0, i * 6).addBox(x, y, -2.0F, arm, 1.0F, 4.0F, new CubeDeformation(0.7F, 0.1F, 0.7F)), PartPose.ZERO);
        }
        return LayerDefinition.create(mesh, 32, 64);
    }

    @Override
    public void setupAnim(State state) {
        super.setupAnim(state);
        for (int i = 0; i < this.parts.length; i++) this.parts[i].visible = (state.rings & 1 << i) != 0;
    }
}
