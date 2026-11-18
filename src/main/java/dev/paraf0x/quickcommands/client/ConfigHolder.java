package dev.paraf0x.quickcommands.client;

import dev.paraf0x.quickcommands.core.Config;
import dev.paraf0x.quickcommands.core.Shortcut;
import dev.paraf0x.quickcommands.core.Store;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/** Process-wide config, loaded on first use. Client thread only. */
public final class ConfigHolder {
    private static final Logger LOG = LoggerFactory.getLogger("quick-commands");
    private static Config config;

    private ConfigHolder() {}

    static Path file() {
        return FabricLoader.getInstance().getConfigDir().resolve("quick-commands.json");
    }

    public static Config get() {
        if (config == null) config = Store.load(file());
        return config;
    }

    /** Replaces the shortcut list, keeps the counts. */
    public static void setShortcuts(List<Shortcut> shortcuts) {
        config = new Config(new ArrayList<>(shortcuts), get().usage());
    }

    /** Synchronous atomic write on the client thread; fine for a file this small. IO errors are logged, never thrown. */
    public static void save() {
        try {
            Store.write(file(), get());
        } catch (RuntimeException ex) {
            LOG.warn("Could not write {}", file(), ex);
        }
    }
}
