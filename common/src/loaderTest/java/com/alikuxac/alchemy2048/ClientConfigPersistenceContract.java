package com.alikuxac.alchemy2048;

import com.alikuxac.alchemy2048.config.ClientConfig;
import com.alikuxac.alchemy2048.menu.client.GuiTheme;
import com.alikuxac.alchemy2048.menu.client.TileNumberDisplay;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.*;

public abstract class ClientConfigPersistenceContract {
    @TempDir
    protected Path directory;
    protected abstract void bind();
    protected abstract void load(Path file);
    protected abstract void unload();

    @BeforeEach
    void bindConfig() {
        ClientConfig.resetForTests();
        bind();
    }

    @AfterEach
    void cleanup() {
        close();
        ClientConfig.resetForTests();
    }

    @Test
    void savesDisplayOptionsAndRestoresThemAfterReopeningTheFile() throws IOException {
        Files.writeString(file(), "playUiSounds = false\nshowTileTooltip = false\n");
        open();
        ClientConfig.theme = GuiTheme.RETRO_2048;
        ClientConfig.numberDisplay = TileNumberDisplay.NONE;
        ClientConfig.saveToSpec.run();
        try (var saved = CommentedFileConfig.builder(file()).sync().build()) {
            saved.load();
            assertEquals("retro_2048", saved.get("theme"));
            assertEquals("none", saved.get("numberDisplay"));
            assertEquals(Boolean.FALSE, saved.get("playUiSounds"));
            assertEquals(Boolean.FALSE, saved.get("showTileTooltip"));
        }

        close();
        ClientConfig.resetToDefaults();
        open();
        assertEquals(GuiTheme.RETRO_2048, ClientConfig.theme);
        assertEquals(TileNumberDisplay.NONE, ClientConfig.numberDisplay);
        assertFalse(ClientConfig.playUiSounds);
        assertFalse(ClientConfig.showTileTooltip);

        close();
        Files.writeString(file(), "theme = \"minimal\"\nnumberDisplay = \"tier_index\"\n");
        open();
        assertEquals(GuiTheme.MINIMAL, ClientConfig.theme);
        assertEquals(TileNumberDisplay.TIER_INDEX, ClientConfig.numberDisplay);
    }

    @Test
    void missingValuesUseExistingDefaults() {
        open();
        assertDefaults();
    }

    @Test
    void wrongTypesAreCorrectedByTheLoader() throws IOException {
        Files.writeString(file(), "theme = 42\nnumberDisplay = false\nplayUiSounds = 1\nshowTileTooltip = 42\n");
        open();
        assertDefaults();
    }

    @Test
    void unknownNamesFallBackThroughExistingEnumValidation() throws IOException {
        Files.writeString(file(), "theme = \"unknown\"\nnumberDisplay = \"\"\n");
        open();
        assertDefaults();
    }

    @Test
    void savingWithoutALoadedConfigReportsFailure() {
        assertThrows(RuntimeException.class, () -> ClientConfig.saveToSpec.run());
    }

    private void assertDefaults() {
        assertEquals(GuiTheme.DARK, ClientConfig.theme);
        assertEquals(TileNumberDisplay.EXPONENTIAL, ClientConfig.numberDisplay);
        assertTrue(ClientConfig.playUiSounds);
        assertTrue(ClientConfig.showTileTooltip);
    }

    private Path file() {
        return directory.resolve("alchemy2048-client.toml");
    }

    private void open() {
        load(file());
        ClientConfig.syncFromSpec();
    }

    private void close() {
        unload();
    }
}
