package tungnn.tutor.java.tool.hub.core;

import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.FileTime;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.pf4j.CompoundPluginDescriptorFinder;
import org.pf4j.DefaultPluginLoader;
import org.pf4j.DefaultPluginManager;
import org.pf4j.ManifestPluginDescriptorFinder;
import org.pf4j.PluginClassLoader;
import org.pf4j.PluginDescriptor;
import org.pf4j.PluginDescriptorFinder;
import org.pf4j.PluginLoader;
import org.pf4j.PluginManager;
import org.pf4j.PluginWrapper;
import org.pf4j.PropertiesPluginDescriptorFinder;
import org.pf4j.util.FileUtils;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolExtension;

public class PluginService {
    private static final Logger log = LoggerFactory.getLogger(PluginService.class);
    private final PluginManager pm;
    private final ToolRegistry registry;
    private final Path dataRoot;
    private final Path pluginsDir;
    private final Set<String> allowedPlugins;
    private final Map<Path, String> zipToPlugin = new HashMap<>();
    private final PluginDescriptorFinder descriptorFinder = new CompoundPluginDescriptorFinder()
            .add(new PropertiesPluginDescriptorFinder())
            .add(new ManifestPluginDescriptorFinder());

    public PluginService(Path pluginsDir, Path dataRoot, Set<String> allowedPlugins, ToolRegistry registry) {
        this.pluginsDir = pluginsDir;
        this.allowedPlugins = Set.copyOf(allowedPlugins);
        this.pm = newPluginManager(pluginsDir);
        this.registry = registry;
        this.dataRoot = dataRoot;
        pm.addPluginStateListener(
                e -> log.info("[{}] {} -> {}", e.getPlugin().getPluginId(), e.getOldState(), e.getPluginState()));
    }

    private static PluginManager newPluginManager(Path pluginsDir) {
        return new DefaultPluginManager(pluginsDir) {
            @Override
            protected PluginLoader createPluginLoader() {
                return new DefaultPluginLoader(this) {
                    @Override
                    protected PluginClassLoader createPluginClassLoader(Path path, PluginDescriptor descriptor) {
                        return new IsolatedPluginClassLoader(
                                pluginManager, descriptor, PluginService.class.getClassLoader());
                    }
                };
            }
        };
    }

    private static Path expandedDir(Path zip) {
        String n = zip.getFileName().toString();
        return zip.resolveSibling(n.substring(0, n.length() - ".zip".length()));
    }

    private static Path key(Path zip) {
        return zip.toAbsolutePath().normalize();
    }

    private static void deleteRecursively(Path p) {
        if (!Files.exists(p)) return;
        try (var s = Files.walk(p)) {
            s.sorted(Comparator.reverseOrder()).forEach(f -> f.toFile().delete());
        } catch (IOException e) {
            log.warn("Unable to delete {}", p, e);
        }
    }

    boolean isAllowed(String pluginId) {
        return allowedPlugins.isEmpty() || allowedPlugins.contains(pluginId);
    }

    public synchronized void loadAll() {
        if (!allowedPlugins.isEmpty()) log.info("Plugin allow-list: {}", allowedPlugins);
        List<Path> zips;
        try (var s = Files.list(pluginsDir)) {
            zips = s.filter(f -> f.getFileName().toString().toLowerCase().endsWith(".zip"))
                    .filter(Files::isRegularFile)
                    .sorted(Comparator.comparing(PluginService::lastModified))
                    .toList();
        } catch (IOException e) {
            log.error("Unable to list plugins directory {}", pluginsDir, e);
            return;
        }
        // oldest first, so when several zips share a plugin id the newest wins
        zips.forEach(this::loadOne);
    }

    private static FileTime lastModified(Path p) {
        try {
            return Files.getLastModifiedTime(p);
        } catch (IOException e) {
            return FileTime.fromMillis(0);
        }
    }

    public synchronized void loadOne(Path zip) {
        Path zipKey = key(zip);
        String previous = zipToPlugin.get(zipKey);
        if (previous != null) unloadOne(previous);
        try {
            Path dir = expandedDir(zip);
            deleteRecursively(dir);
            dir = FileUtils.expandIfZip(zip);
            PluginDescriptor descriptor = descriptorFinder.find(dir);
            String id = descriptor.getPluginId();
            if (!isAllowed(id)) {
                log.info("Plugin '{}' from {} is not in the allow-list, skipping", id, zip.getFileName());
                deleteRecursively(dir);
                return;
            }
            if (pm.getPlugin(id) != null) {
                log.info(
                        "Plugin '{}' is already loaded from another file, replacing it with {}", id, zip.getFileName());
                unloadOne(id);
            }
            String loaded = pm.loadPlugin(dir);
            if (loaded == null) {
                log.warn("Unable to load plugin: {}", zip);
                return;
            }
            zipToPlugin.put(zipKey, loaded);
            pm.startPlugin(loaded);
            registerExtensions(loaded);
        } catch (Throwable e) {
            log.error("Error loading plugin {}", zip, e);
        }
    }

    public synchronized void unloadOne(String pluginId) {
        PluginWrapper w = pm.getPlugin(pluginId);
        registry.unregisterPlugin(pluginId);
        zipToPlugin.values().removeIf(pluginId::equals);
        if (w == null) return;
        pm.stopPlugin(pluginId);
        pm.unloadPlugin(pluginId);
        deleteRecursively(w.getPluginPath());
    }

    public synchronized void unloadZip(Path zip) {
        String id = zipToPlugin.get(key(zip));
        if (id == null) {
            deleteRecursively(expandedDir(zip));
            return;
        }
        unloadOne(id);
    }

    public synchronized void shutdown() {
        registry.unregisterAll();
        pm.stopPlugins();
    }

    private void registerExtensions(String pluginId) {
        for (ToolExtension ext : createExtensions(pluginId)) {
            try {
                registry.register(pluginId, ext, newContext(pluginId));
            } catch (Exception e) {
                log.error("Unable to register tools of plugin {}", pluginId, e);
            }
        }
    }

    private List<ToolExtension> createExtensions(String pluginId) {
        var thread = Thread.currentThread();
        var previous = thread.getContextClassLoader();
        // a constructor may run a ServiceLoader, which would otherwise pick up the host's providers of an
        // interface that the plugin bundles its own copy of
        thread.setContextClassLoader(pm.getPlugin(pluginId).getPluginClassLoader());
        try {
            return pm.getExtensions(ToolExtension.class, pluginId);
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    private ToolContext newContext(String pluginId) throws IOException {
        Path dir = Files.createDirectories(dataRoot.resolve(pluginId));
        return new DefaultToolContext(LoggerFactory.getLogger("plugin." + pluginId), dir);
    }
}
