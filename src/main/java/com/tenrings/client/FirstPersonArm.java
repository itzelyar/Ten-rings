package com.tenrings.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import com.tenrings.entity.FlyingRing;
import com.tenrings.item.RingsItem;
import com.tenrings.power.RingPower;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.player.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.player.AvatarRenderer;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.player.PlayerModelPart;
import net.minecraft.world.entity.player.PlayerModelType;
import net.minecraftforge.client.event.RenderHandEvent;

/**
 * What you see of yourself while you hold rings: your own arm, and the chosen ring on it.
 * Minecraft only draws your arm when the hand is empty, so this does the same as the game does for an empty hand.
 */
final class FirstPersonArm {
    private FirstPersonArm() {}

    /** So much higher than on the arm that others see, so that the ring doesn't cover your fingers. */
    private static final float WRIST = 2.0F;

    private static ArmRingsModel wide, slim;

    static void setModels(ArmRingsModel wide, ArmRingsModel slim) {
        FirstPersonArm.wide = wide;
        FirstPersonArm.slim = slim;
    }

    /** True = the game doesn't draw anything for this hand. */
    static boolean onRenderHand(RenderHandEvent event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (player == null || RingsItem.rings(event.getItemStack()) == 0) return false;
        if (player.isInvisible() || player.isScoping()) return true;
        HumanoidArm arm = event.getHand() == InteractionHand.MAIN_HAND ? player.getMainArm() : player.getMainArm().getOpposite();
        PoseStack pose = event.getPoseStack();
        pose.pushPose();
        moveToArm(pose, arm == HumanoidArm.RIGHT ? 1.0F : -1.0F, event.getSwingProgress(), event.getEquipProgress());
        drawArm(pose, event.getNodeCollector(), event.getPackedLight(), player, arm, RingsHud.selected(event.getItemStack()));
        pose.popPose();
        return true;
    }

    /** The same numbers as in Minecraft (ItemInHandRenderer.renderPlayerArm). side: 1 = right, -1 = left. */
    private static void moveToArm(PoseStack pose, float side, float swing, float down) {
        float root = Mth.sqrt(swing);
        pose.translate(side * (-0.3F * Mth.sin(root * Mth.PI) + 0.64F), 0.4F * Mth.sin(root * Mth.TWO_PI) - 0.6F - down * 0.6F, -0.4F * Mth.sin(swing * Mth.PI) - 0.72F);
        pose.mulPose(Axis.YP.rotationDegrees(side * 45.0F));
        pose.mulPose(Axis.YP.rotationDegrees(side * Mth.sin(root * Mth.PI) * 70.0F));
        pose.mulPose(Axis.ZP.rotationDegrees(side * Mth.sin(swing * swing * Mth.PI) * -20.0F));
        pose.translate(-side, 3.6F, 3.5F);
        pose.mulPose(Axis.ZP.rotationDegrees(side * 120.0F));
        pose.mulPose(Axis.XP.rotationDegrees(200.0F));
        pose.mulPose(Axis.YP.rotationDegrees(side * -135.0F));
        pose.translate(side * 5.6F, 0.0F, 0.0F);
    }

    private static void drawArm(PoseStack pose, SubmitNodeCollector collector, int light, LocalPlayer player, HumanoidArm arm, int chosen) {
        AvatarRenderer<AbstractClientPlayer> renderer = Minecraft.getInstance().getEntityRenderDispatcher().getPlayerRenderer(player);
        Identifier skin = player.getSkin().body().texturePath();
        boolean right = arm == HumanoidArm.RIGHT, thin = player.getSkin().model() == PlayerModelType.SLIM;
        if (right) renderer.renderRightHand(pose, collector, light, skin, player.isModelPartShown(PlayerModelPart.RIGHT_SLEEVE));
        else renderer.renderLeftHand(pose, collector, light, skin, player.isModelPartShown(PlayerModelPart.LEFT_SLEEVE));

        ArmRingsModel model = thin ? slim : wide;
        if (model == null) return;
        PlayerModel body = renderer.getModel();
        ModelPart part = right ? body.rightArm : body.leftArm; // the game has just put it into the right place
        part.translateAndRotate(pose);
        pose.translate(0.0F, -WRIST / 16.0F, 0.0F);
        for (int i = 0; i < RingPower.COUNT; i++) {
            boolean onThisArm = i % 2 == 0 == right;
            // all ten rings: five on each arm. One ring: always next to your hand, whatever arm it is on when others look at you
            if (chosen == RingPower.ULTIMATE ? !onThisArm : chosen != i) continue;
            if (FlyingRing.isInTheAir(player, i)) continue;
            pose.pushPose();
            if (chosen != RingPower.ULTIMATE) {
                float across = onThisArm ? 0.0F : (thin ? 1.0F : 2.0F) * (right ? -1.0F : 1.0F);
                pose.translate(across / 16.0F, i / 2 * ArmRingsModel.GAP / 16.0F, 0.0F);
            }
            ArmRingsLayer.draw(model, 1 << i, pose, collector, light, 0);
            pose.popPose();
        }
    }
}
