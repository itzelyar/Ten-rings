package com.tenrings.client;

import com.tenrings.entity.FlyingRing;
import com.tenrings.item.RingsItem;
import com.tenrings.network.Network;
import com.tenrings.network.RingPacket;
import com.tenrings.power.Cooldowns;
import com.tenrings.power.RingPower;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.HitResult;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.RenderHandEvent;

import java.util.function.Predicate;

/** The mouse: Ctrl + scroll chooses a power, left-click throws the rings. */
final class RingsInput {
    private RingsInput() {}

    private static boolean registered;

    /** Only the first call does anything. */
    static synchronized void register() {
        if (registered) return;
        registered = true;
        InputEvent.MouseScrollingEvent.BUS.addListener((Predicate<InputEvent.MouseScrollingEvent>) RingsInput::onScroll);
        InputEvent.InteractionKeyMappingTriggered.BUS.addListener((Predicate<InputEvent.InteractionKeyMappingTriggered>) RingsInput::onClick);
        RenderHandEvent.BUS.addListener((Predicate<RenderHandEvent>) FirstPersonArm::onRenderHand);
    }

    /** True = the hotbar doesn't scroll. */
    private static boolean onScroll(InputEvent.MouseScrollingEvent event) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        if (player == null || !mc.hasControlDown() || event.getDeltaY() == 0.0) return false;
        ItemStack rings = RingsItem.held(player);
        if (rings.isEmpty()) return false;
        int before = RingsHud.selected(rings), next = RingsItem.next(rings, before, event.getDeltaY() < 0.0 ? 1 : -1);
        if (next != before) {
            Network.sendToServer(new RingPacket(next));
            player.playSound(SoundEvents.AMETHYST_BLOCK_CHIME, 0.7F, 1.2F + next * 0.05F);
        }
        RingsHud.flashPower = next;
        RingsHud.flashUntil = System.currentTimeMillis() + 1500;
        return true;
    }

    /** True = the normal left-click doesn't happen. You can still break blocks with rings in your hand. */
    private static boolean onClick(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isAttack() || mc.player == null || RingsItem.rings(mc.player.getMainHandItem()) == 0) return false;
        if (mc.hitResult != null && mc.hitResult.getType() == HitResult.Type.BLOCK) return false;
        if (!Cooldowns.canThrow(mc.player, 0)) return true; // a ring is still busy
        Cooldowns.thrown(mc.player, FlyingRing.THROW_TICKS + 3);
        Network.sendToServer(new RingPacket(RingPacket.THROW));
        return true;
    }
}
