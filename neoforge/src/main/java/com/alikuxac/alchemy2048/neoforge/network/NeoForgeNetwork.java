package com.alikuxac.alchemy2048.neoforge.network;

import com.alikuxac.alchemy2048.Alchemy2048Common;
import com.alikuxac.alchemy2048.network.ClaimPayload;
import com.alikuxac.alchemy2048.network.MoveGridPayload;
import com.alikuxac.alchemy2048.network.MatrixPayloadHandlers;
import com.alikuxac.alchemy2048.network.SelectPresetPayload;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.handling.IPayloadContext;

public final class NeoForgeNetwork {
    private NeoForgeNetwork() {}

    public static void register(RegisterPayloadHandlersEvent event) {
        var registrar = event.registrar(Alchemy2048Common.MOD_ID).versioned("1.0.0");

        registrar.playToServer(
                MoveGridPayload.TYPE,
                MoveGridPayload.STREAM_CODEC,
                NeoForgeNetwork::handleMoveGrid
        );

        registrar.playToServer(
                ClaimPayload.TYPE,
                ClaimPayload.STREAM_CODEC,
                NeoForgeNetwork::handleClaim
        );

        registrar.playToServer(
                SelectPresetPayload.TYPE,
                SelectPresetPayload.STREAM_CODEC,
                NeoForgeNetwork::handleSelectPreset
        );
    }

    private static void handleMoveGrid(MoveGridPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) MatrixPayloadHandlers.move(payload, player);
        });
    }

    private static void handleClaim(ClaimPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) MatrixPayloadHandlers.claim(payload, player);
        });
    }

    private static void handleSelectPreset(SelectPresetPayload payload, IPayloadContext context) {
        context.enqueueWork(() -> {
            if (context.player() instanceof ServerPlayer player) MatrixPayloadHandlers.selectPreset(payload, player);
        });
    }

}
