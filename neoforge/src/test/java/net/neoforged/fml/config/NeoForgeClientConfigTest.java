package net.neoforged.fml.config;

import com.alikuxac.alchemy2048.ClientConfigPersistenceContract;
import com.alikuxac.alchemy2048.neoforge.config.NeoForgeConfigs;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.fml.loading.FMLPaths;
import net.neoforged.neoforgespi.language.IModInfo;

import java.lang.reflect.Proxy;
import java.nio.file.Path;
import java.util.concurrent.locks.ReentrantLock;

// Use the loader's own file lifecycle without launching Minecraft.
class NeoForgeClientConfigTest extends ClientConfigPersistenceContract {
    @Override
    protected void bind() {
        FMLPaths.loadAbsolutePaths(directory);
        NeoForgeConfigs.bind();
    }

    @Override
    protected void load(Path file) {
        IModInfo info = (IModInfo) Proxy.newProxyInstance(IModInfo.class.getClassLoader(),
                new Class<?>[]{IModInfo.class}, (proxy, method, args) -> {
                    if (method.getName().equals("getModId")) return "alchemy2048";
                    throw new UnsupportedOperationException(method.getName());
                });
        ModContainer container = new ModContainer(info) {
            @Override
            public IEventBus getEventBus() {
                return null;
            }
        };
        ModConfig config = new ModConfig(ModConfig.Type.CLIENT, NeoForgeConfigs.CLIENT_SPEC,
                container, file.getFileName().toString(), new ReentrantLock());
        ConfigTracker.loadConfig(config, file, ModConfigEvent.Loading::new);
    }

    @Override
    protected void unload() {
        NeoForgeConfigs.CLIENT_SPEC.acceptConfig(null);
    }
}
