package com.alikuxac.alchemy2048.core;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.SignalGetter;

public final class MatrixRedstoneControl {
    private static final Direction[] FACES = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
    private int previousMask = -1;

    public static int readSignals(SignalGetter level, BlockPos pos) {
        int mask = 0;
        for (int i = 0; i < FACES.length; i++) {
            Direction face = FACES[i];
            if (level.getSignal(pos.relative(face), face) > 0) mask |= 1 << i;
        }
        return mask;
    }

    public int update(int mask) {
        int edges = previousMask < 0 ? 0 : mask & ~previousMask;
        previousMask = mask;
        return edges;
    }
}
