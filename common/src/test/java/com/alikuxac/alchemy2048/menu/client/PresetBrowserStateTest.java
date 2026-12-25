package com.alikuxac.alchemy2048.menu.client;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class PresetBrowserStateTest {
    @Test
    void refreshesAtTenTickIntervalsAndResetsAfterOpening() {
        PresetBrowserState state = new PresetBrowserState();
        state.refreshed(20);
        for (int refresh = 0; refresh < 3; refresh++) {
            for (int tick = 1; tick < 10; tick++) assertFalse(state.tick());
            assertTrue(state.tick());
        }
        for (int tick = 0; tick < 5; tick++) assertFalse(state.tick());
        state.refreshed(20);
        for (int tick = 1; tick < 10; tick++) assertFalse(state.tick());
        assertTrue(state.tick());
    }

    @Test
    void clampsPagesWhenRecipesShrinkDisappearOrReturn() {
        PresetBrowserState state = new PresetBrowserState();
        state.refreshed(33);
        assertEquals(3, state.pageCount(33));
        assertTrue(state.scroll(-1, 33));
        assertTrue(state.scroll(-1, 33));
        assertEquals(2, state.page());
        assertFalse(state.scroll(-1, 33));
        state.refreshed(32);
        assertEquals(1, state.page());
        state.refreshed(16);
        assertEquals(0, state.page());
        state.refreshed(0);
        assertEquals(0, state.page());
        assertEquals(1, state.pageCount(0));
        assertFalse(state.scroll(1, 0));
        state.refreshed(17);
        assertTrue(state.scroll(-1, 17));
        assertEquals(1, state.page());
        assertFalse(state.scroll(0, 17));
        assertTrue(state.scroll(1, 17));
        assertEquals(0, state.page());
    }
}
