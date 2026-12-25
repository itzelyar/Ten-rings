package com.tenrings.network;

import com.tenrings.TenRings;
import net.minecraftforge.network.Channel.VersionTest;
import net.minecraftforge.network.ChannelBuilder;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.SimpleChannel;

/** Two messages, both from the client to the server: "I want this power" and "I throw my rings". */
public final class Network {
    private Network() {}

    private static final int PROTOCOL_VERSION = 1;

    public static final SimpleChannel CHANNEL = ChannelBuilder
            .named(TenRings.id("main"))
            .clientAcceptedVersions(VersionTest.exact(PROTOCOL_VERSION))
            .serverAcceptedVersions(VersionTest.exact(PROTOCOL_VERSION))
            .networkProtocolVersion(PROTOCOL_VERSION)
            .simpleChannel()
                .play()
                    .serverbound()
                        .addMain(RingPacket.class, RingPacket.STREAM_CODEC, RingPacket::handle)
            .build();

    /** Called while the game loads, so the channel exists before anybody connects. */
    public static void init() {
        TenRings.LOGGER.debug("Ten Rings network channel ready: {}", CHANNEL.getName());
    }

    public static void sendToServer(Object message) {
        CHANNEL.send(message, PacketDistributor.SERVER.noArg());
    }
}
