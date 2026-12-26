package com.tenrings.world;

import com.tenrings.power.RingPower;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraftforge.event.RegisterCommandsEvent;

/** /tenrings: where the ten shrines are. Only with cheats. Click on one to get the command that brings you there. */
public final class ShrineCommand {
    private ShrineCommand() {}

    public static void register(RegisterCommandsEvent event) {
        event.getDispatcher().register(Commands.literal("tenrings")
                .requires(Commands.hasPermission(Commands.LEVEL_GAMEMASTERS))
                .executes(context -> list(context.getSource())));
    }

    private static int list(CommandSourceStack source) {
        RingShrines shrines = RingShrines.get(source.getServer().overworld());
        for (RingShrines.Shrine s : shrines.all()) {
            int color = RingPower.color(s.power.ordinal());
            String tp = "/execute in minecraft:overworld run tp @s " + s.x + " " + (s.y + 1) + " " + (s.z + 5) + " 180 0";
            source.sendSuccess(() -> Component.translatable("command.tenrings.shrine", RingPower.name(s.power.ordinal()), s.x, s.y, s.z)
                    .withStyle(style -> style.withColor(color).withClickEvent(new ClickEvent.SuggestCommand(tp))), false);
        }
        return shrines.all().size();
    }
}
