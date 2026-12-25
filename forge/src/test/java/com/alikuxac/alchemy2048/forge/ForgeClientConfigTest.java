package com.alikuxac.alchemy2048.forge;

import com.alikuxac.alchemy2048.ClientConfigPersistenceContract;
import com.alikuxac.alchemy2048.forge.config.ForgeConfigs;
import com.electronwill.nightconfig.core.file.CommentedFileConfig;

import java.nio.file.Path;

class ForgeClientConfigTest extends ClientConfigPersistenceContract {
    private CommentedFileConfig config;
    @Override
    protected void bind() {
        ForgeConfigs.bind();
    }

    @Override
    protected void load(Path file) {
        config = CommentedFileConfig.builder(file).sync().build();
        config.load();
        ForgeConfigs.CLIENT_SPEC.setConfig(config);
    }

    @Override
    protected void unload() {
        ForgeConfigs.CLIENT_SPEC.setConfig(null);
        if (config != null) {
            config.close();
            config = null;
        }
    }
}
