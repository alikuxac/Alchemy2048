package com.alikuxac.alchemy2048.menu.client;

final class PresetBrowserState {
    static final int PAGE_SIZE = 16;
    private int ticksUntilRefresh = 10;
    private int page;

    boolean tick() {
        if (--ticksUntilRefresh > 0) return false;
        ticksUntilRefresh = 10;
        return true;
    }

    void refreshed(int count) {
        ticksUntilRefresh = 10;
        page = Math.clamp(page, 0, pageCount(count) - 1);
    }

    int page() {
        return page;
    }

    int pageCount(int count) {
        return Math.max(1, (count + PAGE_SIZE - 1) / PAGE_SIZE);
    }

    boolean scroll(double delta, int count) {
        if (delta == 0) return false;
        int previous = page;
        page = Math.clamp(page + (delta < 0 ? 1 : -1), 0, pageCount(count) - 1);
        return page != previous;
    }
}
