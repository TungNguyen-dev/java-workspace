package tungnn.tutor.java.tool.hub.core;

import java.io.IOException;
import java.net.URL;
import java.util.Enumeration;
import org.pf4j.PluginClassLoader;
import org.pf4j.PluginDescriptor;
import org.pf4j.PluginManager;

class IsolatedPluginClassLoader extends PluginClassLoader {

    private static final String HOST_HIDDEN_PREFIX = "META-INF/services/io.micrometer.context.";

    IsolatedPluginClassLoader(PluginManager manager, PluginDescriptor descriptor, ClassLoader parent) {
        super(manager, descriptor, parent);
    }

    @Override
    public Enumeration<URL> getResources(String name) throws IOException {
        // The host lists providers (spring-security) whose interface it does not ship, loading them from a plugin
        // that bundles micrometer context-propagation fails with NoClassDefFoundError
        return name.startsWith(HOST_HIDDEN_PREFIX) ? findResources(name) : super.getResources(name);
    }
}
