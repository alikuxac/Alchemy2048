package com.alikuxac.alchemy2048;

import com.alikuxac.alchemy2048.core.MatrixRedstoneControl;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.SignalGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.material.FluidState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class MatrixRedstoneControlTest {
    @BeforeAll
    static void bootstrap() {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }

    @Test
    void poweredRepeatersPointingIntoEachFaceAreReadOnTheCorrectSide() {
        Direction[] faces = {Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST};
        for (int i = 0; i < faces.length; i++) {
            var world = new TestSignals();
            // Repeater FACING is its input side; output points back toward the matrix.
            world.blocks.put(BlockPos.ZERO.relative(faces[i]), Blocks.REPEATER.defaultBlockState()
                    .setValue(BlockStateProperties.HORIZONTAL_FACING, faces[i])
                    .setValue(BlockStateProperties.POWERED, true));
            assertEquals(1 << i, MatrixRedstoneControl.readSignals(world, BlockPos.ZERO), faces[i].toString());
        }
    }

    @Test
    void repeatersPointingAwayAndVerticalSourcesDoNotControlTheBoard() {
        var world = new TestSignals();
        world.blocks.put(BlockPos.ZERO.north(), Blocks.REPEATER.defaultBlockState()
                .setValue(BlockStateProperties.HORIZONTAL_FACING, Direction.SOUTH)
                .setValue(BlockStateProperties.POWERED, true));
        world.blocks.put(BlockPos.ZERO.above(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        world.blocks.put(BlockPos.ZERO.below(), Blocks.REDSTONE_BLOCK.defaultBlockState());
        assertEquals(0, MatrixRedstoneControl.readSignals(world, BlockPos.ZERO));
    }

    @Test
    void heldSignalsAndInitialChunkPowerDoNotRepeatButNewFacesProduceEdges() {
        var control = new MatrixRedstoneControl();
        assertEquals(0, control.update(1), "Initial power is the chunk-load baseline");
        assertEquals(0, control.update(1));
        assertEquals(2, control.update(3));
        assertEquals(0, control.update(0));
        assertEquals(15, control.update(15));
        assertEquals(0, control.update(15), "Edges already sampled during a pause must not queue");
    }

    private static class TestSignals implements SignalGetter {
        final Map<BlockPos, BlockState> blocks = new HashMap<>();
        @Override public BlockState getBlockState(BlockPos pos) { return blocks.getOrDefault(pos, Blocks.AIR.defaultBlockState()); }
        @Override public BlockEntity getBlockEntity(BlockPos pos) { return null; }
        @Override public FluidState getFluidState(BlockPos pos) { return getBlockState(pos).getFluidState(); }
        @Override public int getHeight() { return 384; }
        @Override public int getMinBuildHeight() { return -64; }
    }
}
