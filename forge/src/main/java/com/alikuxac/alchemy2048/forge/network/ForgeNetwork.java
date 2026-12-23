package com.alikuxac.alchemy2048.forge.network;

import com.alikuxac.alchemy2048.Alchemy2048Common;
import com.alikuxac.alchemy2048.network.ClaimPayload;
import com.alikuxac.alchemy2048.network.MoveGridPayload;
import com.alikuxac.alchemy2048.network.MatrixPayloadHandlers;
import com.alikuxac.alchemy2048.network.SelectPresetPayload;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.PacketFlow;
import net.minecraftforge.event.network.CustomPayloadEvent;
import net.minecraftforge.network.ChannelBuilder;

public final class ForgeNetwork {
    private ForgeNetwork() {}

    public static void register() {
        ChannelBuilder.named(Alchemy2048Common.id("main"))
                .payloadChannel()
                .play().flow(PacketFlow.SERVERBOUND)
                .addMain(MoveGridPayload.TYPE, codec(MoveGridPayload.STREAM_CODEC), ForgeNetwork::handleMoveGrid)
                .addMain(ClaimPayload.TYPE, codec(ClaimPayload.STREAM_CODEC), ForgeNetwork::handleClaim)
                .addMain(SelectPresetPayload.TYPE, codec(SelectPresetPayload.STREAM_CODEC), ForgeNetwork::handleSelectPreset)
                .build();
    }

    @SuppressWarnings("unchecked")
    private static <B extends FriendlyByteBuf, V> StreamCodec<B, V> codec(StreamCodec<? super B, V> codec) {
        return (StreamCodec<B, V>) codec;
    }

    private static void handleMoveGrid(MoveGridPayload payload, CustomPayloadEvent.Context context) {
        context.enqueueWork(() -> MatrixPayloadHandlers.move(payload, context.getSender()));
        context.setPacketHandled(true);
    }

    private static void handleClaim(ClaimPayload payload, CustomPayloadEvent.Context context) {
        context.enqueueWork(() -> MatrixPayloadHandlers.claim(payload, context.getSender()));
        context.setPacketHandled(true);
    }

    private static void handleSelectPreset(SelectPresetPayload payload, CustomPayloadEvent.Context context) {
        context.enqueueWork(() -> MatrixPayloadHandlers.selectPreset(payload, context.getSender()));
        context.setPacketHandled(true);
    }

}
