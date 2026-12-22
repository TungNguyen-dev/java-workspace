package tungnn.tutor.java.tool.doctrans.tcm.core.glossary;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.net.JarURLConnection;
import java.net.URISyntaxException;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.Objects;
import java.util.jar.JarEntry;
import tungnn.tutor.java.foundation.io.resource.ResourceUtils;
import tungnn.tutor.java.tool.doctrans.core.glossary.Glossary;

public final class ClasspathGlossarySource implements GlossarySource {

    public static final String DEFAULT_RESOURCE = "glossary";

    private static final String ANCHOR_FILE = "glossary.csv";

    private final String resource;

    public ClasspathGlossarySource(String resource) {
        this.resource = Objects.requireNonNull(resource, "resource must not be null");
    }

    public static ClasspathGlossarySource defaults() {
        return new ClasspathGlossarySource(DEFAULT_RESOURCE);
    }

    @Override
    public String describe() {
        return "built-in " + resource;
    }

    @Override
    public Glossary load() throws IOException {
        return GlossaryFormatUtils.isSupported(resource) ? loadFile() : loadDirectory();
    }

    private Glossary loadFile() throws IOException {
        try (var in = ResourceUtils.getResourceAsStream(resource)) {
            if (in == null) {
                throw notFound(resource);
            }
            return parse(resource, in);
        }
    }

    private Glossary loadDirectory() throws IOException {
        // a directory cannot be looked up reliably: a jar may have no entry for it, and another
        // classpath root may have a folder of the same name. So it is located through a file in it
        var anchor = ResourceUtils.getResource(resource + "/" + ANCHOR_FILE);
        if (anchor == null) {
            throw notFound(resource + "/" + ANCHOR_FILE);
        }
        return switch (anchor.getProtocol()) {
            case "file" -> new DirectoryGlossarySource(parentOf(anchor)).load();
            case "jar" -> loadFromJar(anchor);
            default -> throw new IllegalStateException("Unsupported glossary resource location: " + anchor);
        };
    }

    private static Glossary loadFromJar(URL anchor) throws IOException {
        var connection = (JarURLConnection) anchor.openConnection();
        // a cached JarFile is shared with the class loader and must not be closed
        connection.setUseCaches(false);
        try (var jar = connection.getJarFile()) {
            var entryName = connection.getEntryName();
            var prefix = entryName.substring(0, entryName.length() - ANCHOR_FILE.length());
            var names = jar.stream()
                    .filter(entry -> !entry.isDirectory())
                    .map(JarEntry::getName)
                    .filter(name -> name.startsWith(prefix))
                    .map(name -> name.substring(prefix.length()))
                    .filter(GlossaryFormatUtils::isGlossaryPath)
                    .sorted()
                    .toList();
            var merged = Glossary.EMPTY;
            for (var name : names) {
                try (var in = jar.getInputStream(jar.getEntry(prefix + name))) {
                    merged = merged.overriddenBy(parse(name, in));
                }
            }
            return merged;
        }
    }

    private static Path parentOf(URL file) throws IOException {
        try {
            return Path.of(file.toURI()).getParent();
        } catch (URISyntaxException e) {
            throw new IOException("Invalid glossary resource location: " + file, e);
        }
    }

    private static Glossary parse(String name, InputStream in) throws IOException {
        return GlossaryFormatUtils.parse(name, new InputStreamReader(in, StandardCharsets.UTF_8));
    }

    private static IllegalArgumentException notFound(String resource) {
        return new IllegalArgumentException("Glossary resource not found: " + resource);
    }
}
