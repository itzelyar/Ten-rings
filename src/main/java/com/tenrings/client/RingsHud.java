package com.tenrings.client;

import com.tenrings.TenRings;
import com.tenrings.item.RingsItem;
import com.tenrings.power.Cooldowns;
import com.tenrings.power.RingPower;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.AddGuiOverlayLayersEvent;
import net.minecraftforge.client.gui.overlay.ForgeLayeredDraw;
import net.minecraftforge.eventbus.api.listener.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/**
 * The bar with your powers on the left side of the screen, only while you hold rings. A power that isn't ready is dark.
 * The mouse is in RingsInput.
 */
@Mod.EventBusSubscriber(modid = TenRings.MODID, value = Dist.CLIENT)
public final class RingsHud {
    private RingsHud() {}

    private static final int SLOT = 20; // before it is made smaller
    private static final float BAR_SCALE = 0.75F;

    static long flashUntil; // shows the name (and the new choice) before the server has answered
    static int flashPower;

    @SubscribeEvent
    public static void onAddLayers(AddGuiOverlayLayersEvent event) {
        RingsInput.register();
        event.getLayeredDraw().add(ForgeLayeredDraw.PRE_SLEEP_STACK, TenRings.id("ring_powers"), RingsHud::extract);
    }

    static int selected(ItemStack rings) {
        return System.currentTimeMillis() < flashUntil && RingsItem.powers(rings).contains(flashPower) ? flashPower : RingsItem.selected(rings);
    }

    // ------------------------------------------------------------------ the bar

    private static void extract(GuiGraphicsExtractor gg, DeltaTracker delta) {
        try {
            Minecraft mc = Minecraft.getInstance();
            LocalPlayer player = mc.player;
            if (player == null || player.isSpectator()) return;
            ItemStack rings = RingsItem.held(player);
            if (rings.isEmpty()) return;
            List<Integer> powers = RingsItem.powers(rings);
            int selected = selected(rings), width = mc.getWindow().getGuiScaledWidth(), height = mc.getWindow().getGuiScaledHeight();
            int barHeight = SLOT * powers.size();
            // with all ten rings the bar is long: make it as small as it has to be
            float scale = Math.min(BAR_SCALE, (height - 12.0F) / (barHeight + 4.0F));

            gg.pose().pushMatrix();
            gg.pose().translate(4.0F + 2.0F * scale, (height - barHeight * scale) / 2.0F);
            gg.pose().scale(scale, scale);
            try {
                gg.fill(-2, -2, SLOT + 2, barHeight + 2, 0xFF3A2A10);
                gg.fill(-1, -1, SLOT + 1, barHeight + 1, 0xB0000000);
                for (int i = 0; i < powers.size(); i++) {
                    int power = powers.get(i), y = i * SLOT, color = 0xFF000000 | RingPower.color(power);
                    gg.fill(1, y + 1, SLOT - 1, y + SLOT - 1, 0x60403018);
                    if (power == selected) {
                        gg.fill(-1, y - 1, SLOT + 1, y + 1, color);
                        gg.fill(-1, y + SLOT - 1, SLOT + 1, y + SLOT + 1, color);
                        gg.fill(-1, y - 1, 1, y + SLOT + 1, color);
                        gg.fill(SLOT - 1, y - 1, SLOT + 1, y + SLOT + 1, color);
                    }
                    gg.blit(RenderPipelines.GUI_TEXTURED, TenRings.id("textures/gui/power/" + RingPower.id(power) + ".png"), 2, y + 2, 0.0F, 0.0F, 16, 16, 16, 16);
                    int left = Cooldowns.left(player, power);
                    if (left > 0) { // the dark part gets smaller
                        int dark = Math.max(1, Math.round((SLOT - 2) * Math.min(1.0F, left / (float) Math.max(1, RingPower.cooldown(power)))));
                        gg.fill(1, y + 1, SLOT - 1, y + 1 + dark, 0xB0000000);
                    }
                }
            } finally {
                gg.pose().popMatrix();
            }

            if (System.currentTimeMillis() < flashUntil) {
                Component name = RingPower.name(selected);
                gg.text(mc.font, name, width / 2 - mc.font.width(name) / 2, height - 72, 0xFF000000 | RingPower.color(selected), true);
            }
        } catch (RuntimeException e) {
            // never crash the game because of the bar, just skip this frame
        }
    }
}
