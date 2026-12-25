package com.tenrings.network;

import com.tenrings.item.RingsItem;
import com.tenrings.power.Wearer;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.event.network.CustomPayloadEvent;

/** 0 to 10 = "I choose this power", THROW = "I throw my rings". The server checks if you may do that. */
public record RingPacket(int what) {
    public static final int THROW = 100;

    public static final StreamCodec<RegistryFriendlyByteBuf, RingPacket> STREAM_CODEC =
            StreamCodec.ofMember(RingPacket::encode, RingPacket::decode);

    public static void encode(RingPacket message, RegistryFriendlyByteBuf buf) {
        buf.writeVarInt(message.what);
    }

    public static RingPacket decode(RegistryFriendlyByteBuf buf) {
        return new RingPacket(buf.readVarInt());
    }

    public static void handle(RingPacket message, CustomPayloadEvent.Context context) {
        context.enqueueWork(() -> {
            ServerPlayer player = context.getSender();
            if (player == null) return;
            if (message.what == THROW) Wearer.throwRings(player);
            else RingsItem.select(RingsItem.held(player), message.what);
        });
        context.setPacketHandled(true);
    }
}
