package ro.nibiru.core.service.module;

import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.server.PluginDisableEvent;
import org.bukkit.plugin.Plugin;
import ro.nibiru.core.api.Ids;
import ro.nibiru.core.api.NibiruCoreApi;
import ro.nibiru.core.api.module.ModuleInfo;
import ro.nibiru.core.api.module.ModuleRegistry;
import ro.nibiru.core.api.module.NibiruModule;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.logging.Level;
import java.util.logging.Logger;

/** {@link ModuleRegistry}: lifecycle, data folders, cleanup when the owning plugin disables. */
public final class ModuleManager implements ModuleRegistry, Listener {

    private final Path modulesDir;
    private final Logger log;
    private final Supplier<NibiruCoreApi> api;
    /** Core-side cleanup for a module id (commands, pack contributions). */
    private final Consumer<String> cleanup;
    private final Map<String, Entry> modules = new LinkedHashMap<>();

    private static final class Entry {
        final String id;
        final Plugin owner;
        final NibiruModule module;
        ModuleInfo.State state = ModuleInfo.State.DISABLED;
        String error;
        boolean everEnabled;

        Entry(String id, Plugin owner, NibiruModule module) {
            this.id = id;
            this.owner = owner;
            this.module = module;
        }

        ModuleInfo info() {
            return new ModuleInfo(id, owner.getName(), state, error);
        }
    }

    public ModuleManager(Path modulesDir, Logger log, Supplier<NibiruCoreApi> api, Consumer<String> cleanup) {
        this.modulesDir = modulesDir;
        this.log = log;
        this.api = api;
        this.cleanup = cleanup;
    }

    @Override
    public synchronized ModuleInfo register(Plugin owner, NibiruModule module) {
        String id = Ids.require(module.id(), "module");
        if (modules.containsKey(id)) {
            throw new IllegalStateException("Module id '" + id + "' is already registered by " + modules.get(id).owner.getName());
        }
        Entry e = new Entry(id, owner, module);
        modules.put(id, e);
        enable(e);
        log.info("Module " + id + " (" + owner.getName() + ") " + e.state.name().toLowerCase());
        return e.info();
    }

    private void enable(Entry e) {
        try {
            dataFolder(e.id);
            e.module.enable(api.get());
            e.state = ModuleInfo.State.ENABLED;
            e.error = null;
            e.everEnabled = true;
        } catch (Throwable t) {
            e.state = ModuleInfo.State.FAILED;
            e.error = String.valueOf(t);
            log.log(Level.SEVERE, "Module " + e.id + " failed to enable", t);
            cleanup.accept(e.id);
        }
    }

    private void disable(Entry e) {
        if (e.state == ModuleInfo.State.ENABLED) {
            try {
                e.module.disable();
            } catch (Throwable t) {
                log.log(Level.SEVERE, "Module " + e.id + " threw while disabling", t);
            }
        }
        cleanup.accept(e.id);
        e.state = ModuleInfo.State.DISABLED;
    }

    @Override
    public synchronized boolean unregister(String id) {
        Entry e = modules.remove(id);
        if (e == null) return false;
        disable(e);
        log.info("Module " + id + " unregistered");
        return true;
    }

    @Override
    public synchronized Optional<ModuleInfo> reload(String id) {
        Entry e = modules.get(id);
        if (e == null) return Optional.empty();
        reload(e);
        return Optional.of(e.info());
    }

    private void reload(Entry e) {
        if (!e.everEnabled) {
            enable(e); // never came up: try again from scratch
            return;
        }
        try {
            e.module.reload();
            e.state = ModuleInfo.State.ENABLED;
            e.error = null;
        } catch (Throwable t) {
            e.state = ModuleInfo.State.FAILED;
            e.error = String.valueOf(t);
            log.log(Level.SEVERE, "Module " + e.id + " failed to reload", t);
        }
    }

    /** Reloads every module (after the core reloaded its files). Returns the resulting states. */
    public synchronized List<ModuleInfo> reloadAll() {
        List<ModuleInfo> out = new ArrayList<>();
        for (Entry e : modules.values()) {
            reload(e);
            out.add(e.info());
        }
        return out;
    }

    /** Disables every module, newest first (core shutdown). */
    public synchronized void disableAll() {
        List<Entry> list = new ArrayList<>(modules.values());
        for (int i = list.size() - 1; i >= 0; i--) disable(list.get(i));
        modules.clear();
    }

    @Override
    public synchronized Optional<ModuleInfo> info(String id) {
        Entry e = modules.get(id);
        return e == null ? Optional.empty() : Optional.of(e.info());
    }

    @Override
    public synchronized Optional<NibiruModule> get(String id) {
        Entry e = modules.get(id);
        return e == null ? Optional.empty() : Optional.of(e.module);
    }

    @Override
    public synchronized List<ModuleInfo> list() {
        return modules.values().stream().map(Entry::info).toList();
    }

    @Override
    public Path dataFolder(String id) {
        Path dir = modulesDir.resolve(Ids.require(id, "module"));
        try {
            Files.createDirectories(dir);
        } catch (IOException e) {
            throw new UncheckedIOException("Could not create " + dir, e);
        }
        return dir;
    }

    @EventHandler
    public void onPluginDisable(PluginDisableEvent event) {
        List<String> owned;
        synchronized (this) {
            owned = modules.values().stream().filter(e -> e.owner == event.getPlugin()).map(e -> e.id).toList();
        }
        owned.forEach(this::unregister);
    }
}
