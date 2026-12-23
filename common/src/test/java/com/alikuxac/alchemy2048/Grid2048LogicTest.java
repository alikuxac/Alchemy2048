package com.alikuxac.alchemy2048;

import com.alikuxac.alchemy2048.core.Direction2048;
import com.alikuxac.alchemy2048.core.Grid2048Logic;
import org.junit.jupiter.api.Test;

import java.util.Random;

import static org.junit.jupiter.api.Assertions.*;

public class Grid2048LogicTest {
    @Test
    void testSlideLeftSimple() {
        byte[] grid = new byte[16];
        grid[0] = 1;
        grid[1] = 1;
        grid[2] = 0;
        grid[3] = 0;

        boolean changed = Grid2048Logic.slideAndMerge(grid, Direction2048.LEFT);
        assertTrue(changed);
        assertEquals(2, grid[0], "1 + 1 should merge into tier 2");
        assertEquals(0, grid[1]);
        assertEquals(0, grid[2]);
        assertEquals(0, grid[3]);
    }

    @Test
    void testSingleMergePerMoveConstraint() {
        byte[] grid = new byte[16];
        grid[0] = 1;
        grid[1] = 1;
        grid[2] = 1;
        grid[3] = 1;

        boolean changed = Grid2048Logic.slideAndMerge(grid, Direction2048.LEFT);
        assertTrue(changed);
        assertEquals(2, grid[0]);
        assertEquals(2, grid[1]);
        assertEquals(0, grid[2]);
        assertEquals(0, grid[3]);
    }

    @Test
    void testSlideRightWithGap() {
        byte[] grid = new byte[16];
        grid[0] = 1;
        grid[1] = 0;
        grid[2] = 0;
        grid[3] = 1;

        boolean changed = Grid2048Logic.slideAndMerge(grid, Direction2048.RIGHT);
        assertTrue(changed);
        assertEquals(0, grid[0]);
        assertEquals(0, grid[1]);
        assertEquals(0, grid[2]);
        assertEquals(2, grid[3]);
    }

    @Test
    void testSlideDown() {
        byte[] grid = new byte[16];
        grid[0] = 2;
        grid[4] = 0;
        grid[8] = 2;
        grid[12] = 0;

        boolean changed = Grid2048Logic.slideAndMerge(grid, Direction2048.DOWN);
        assertTrue(changed);
        assertEquals(0, grid[0]);
        assertEquals(0, grid[4]);
        assertEquals(0, grid[8]);
        assertEquals(3, grid[12], "2 + 2 moving down should merge to 3 at bottom");
    }

    @Test
    void testSlideUp() {
        byte[] grid = new byte[16];
        grid[12] = 3;
        grid[8] = 3;

        boolean changed = Grid2048Logic.slideAndMerge(grid, Direction2048.UP);
        assertTrue(changed);
        assertEquals(4, grid[0], "3 + 3 moving up should merge to 4 at top");
        assertEquals(0, grid[4]);
        assertEquals(0, grid[8]);
        assertEquals(0, grid[12]);
    }

    @Test
    void testNoMovePossibleWhenFullAndNoMatches() {
        byte[] grid = new byte[]{
                1, 2, 3, 4,
                5, 6, 7, 8,
                9, 10, 11, 12,
                13, 14, 15, 16
        };

        assertFalse(Grid2048Logic.canMove(grid));
        assertFalse(Grid2048Logic.slideAndMerge(grid, Direction2048.LEFT));
        assertFalse(Grid2048Logic.slideAndMerge(grid, Direction2048.RIGHT));
        assertFalse(Grid2048Logic.slideAndMerge(grid, Direction2048.UP));
        assertFalse(Grid2048Logic.slideAndMerge(grid, Direction2048.DOWN));
    }

    @Test
    void testCanMoveWhenMatchesExist() {
        byte[] grid = new byte[]{
                1, 2, 3, 4,
                5, 6, 7, 8,
                9, 10, 11, 12,
                13, 14, 15, 15
        };

        assertTrue(Grid2048Logic.canMove(grid));
    }

    @Test
    void testDirectionFromIdRejectsInvalid() {
        assertEquals(Direction2048.UP, Direction2048.fromId((byte) 0));
        assertEquals(Direction2048.DOWN, Direction2048.fromId((byte) 1));
        assertEquals(Direction2048.LEFT, Direction2048.fromId((byte) 2));
        assertEquals(Direction2048.RIGHT, Direction2048.fromId((byte) 3));
        assertNull(Direction2048.fromId((byte) 4), "Forged direction id must be rejected");
        assertNull(Direction2048.fromId((byte) -1));
    }

    @Test
    void testSpawnRandomTile() {
        byte[] grid = new byte[16];
        Random random = new Random(42);
        int spawned = Grid2048Logic.spawnRandomTile(grid, random);

        assertTrue(spawned >= 0 && spawned < 16);
        assertTrue(grid[spawned] == 1 || grid[spawned] == 2);
    }

    @Test
    void frozenTileSeparatesSlideSegmentsInEveryDirection() {
        for (Direction2048 direction : Direction2048.values()) {
            byte[] grid = new byte[16];
            grid[5] = 2;
            grid[4] = grid[6] = grid[7] = 1;
            grid[1] = grid[9] = grid[13] = 1;
            assertTrue(Grid2048Logic.slideAndMerge(grid, direction, 5));
            assertEquals(2, grid[5], direction + " must preserve the frozen tile");
            assertEquals(16, Grid2048Logic.calculateScore(grid), "No tile may disappear across the barrier");
            if (direction == Direction2048.LEFT) {
                assertEquals(1, grid[4]);
                assertEquals(2, grid[6]);
                assertEquals(0, grid[7]);
            } else if (direction == Direction2048.RIGHT) {
                assertEquals(1, grid[4]);
                assertEquals(0, grid[6]);
                assertEquals(2, grid[7]);
            } else if (direction == Direction2048.UP) {
                assertEquals(1, grid[1]);
                assertEquals(2, grid[9]);
                assertEquals(0, grid[13]);
            } else {
                assertEquals(1, grid[1]);
                assertEquals(0, grid[9]);
                assertEquals(2, grid[13]);
            }
        }
    }

    @Test
    void frozenTileCannotMergeWithAnEqualNeighbor() {
        byte[] grid = new byte[16];
        grid[0] = grid[1] = 2;
        assertFalse(Grid2048Logic.slideAndMerge(grid, Direction2048.LEFT, 0));
        assertEquals(2, grid[0]);
        assertEquals(2, grid[1]);
    }

    @Test
    void frozenTilePreventsGameOverCheckFromCountingBlockedMerge() {
        byte[] grid = new byte[]{
                1, 1, 3, 4,
                5, 6, 7, 8,
                9, 10, 11, 12,
                13, 14, 15, 16
        };

        assertTrue(Grid2048Logic.canMove(grid));
        assertFalse(Grid2048Logic.canMove(grid, 1));
    }

    @Test
    void thermalSpawnPromotesTheSameRollAndDoesNothingOnAFullBoard() {
        Random roll = new Random() {
            @Override public int nextInt(int bound) { return 0; }
            @Override public float nextFloat() { return 0.75f; }
        };
        byte[] normal = new byte[16];
        byte[] thermal = new byte[16];
        assertEquals(0, Grid2048Logic.spawnRandomTile(normal, roll));
        assertEquals(0, Grid2048Logic.spawnRandomTile(thermal, roll, true));
        assertEquals(1, normal[0]);
        assertEquals(2, thermal[0]);
        java.util.Arrays.fill(thermal, (byte) 1);
        assertEquals(-1, Grid2048Logic.spawnRandomTile(thermal, roll, true));
        assertEquals(32, Grid2048Logic.calculateScore(thermal));
    }
}
