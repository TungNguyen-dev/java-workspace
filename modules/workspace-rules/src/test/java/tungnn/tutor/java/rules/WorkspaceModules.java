package tungnn.tutor.java.rules;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Pattern;
import java.util.stream.Stream;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.xml.sax.SAXException;

final class WorkspaceModules {

    private static final Pattern IMPORT = Pattern.compile(
            "^import\\s+(?:static\\s+)?(tungnn\\.tutor\\.java\\.[\\w.]+?)(\\.\\*)?\\s*;", Pattern.MULTILINE);

    record Module(String artifactId, Path directory, Set<String> declared) {}

    private final Map<String, Module> modules = new TreeMap<>();
    private final Map<String, String> ownerByClass = new HashMap<>();
    private final Map<String, Set<String>> ownersByPackage = new HashMap<>();

    private WorkspaceModules() {}

    static WorkspaceModules load(Path root) throws IOException {
        var workspace = new WorkspaceModules();
        for (var pom : pomsUnder(root.resolve("modules"))) {
            var project = parse(pom);
            if ("pom".equals(childText(project, "packaging").orElse("jar"))) {
                continue;
            }
            var artifactId = childText(project, "artifactId").orElseThrow();
            var declared = declaredWithParents(pom);
            workspace.modules.put(artifactId, new Module(artifactId, pom.getParent(), declared));
        }
        for (var module : workspace.modules.values()) {
            workspace.indexSources(module);
        }
        return workspace;
    }

    Set<String> artifactIds() {
        return modules.keySet();
    }

    Path directoryOf(String artifactId) {
        return modules.get(artifactId).directory();
    }

    Set<String> dependenciesOf(String artifactId) throws IOException {
        var module = modules.get(artifactId);
        var dependencies = new LinkedHashSet<>(module.declared());
        for (var source : sourcesOf(module)) {
            var matcher = IMPORT.matcher(Files.readString(source));
            while (matcher.find()) {
                if (matcher.group(2) != null && ownersByPackage.containsKey(matcher.group(1))) {
                    dependencies.addAll(ownersByPackage.get(matcher.group(1)));
                } else {
                    ownerOf(matcher.group(1)).ifPresent(dependencies::add);
                }
            }
        }
        dependencies.remove(artifactId);
        return dependencies;
    }

    private Optional<String> ownerOf(String imported) {
        // strips trailing segments so that nested classes and static members resolve to their top level class
        for (var name = imported; name.contains("."); name = name.substring(0, name.lastIndexOf('.'))) {
            var owner = ownerByClass.get(name);
            if (owner != null) {
                return Optional.of(owner);
            }
        }
        return Optional.empty();
    }

    private void indexSources(Module module) throws IOException {
        var sourceRoot = module.directory().resolve("src/main/java");
        for (var source : sourcesOf(module)) {
            var relative = sourceRoot.relativize(source).toString().replace('\\', '/');
            var className =
                    relative.substring(0, relative.length() - ".java".length()).replace('/', '.');
            ownerByClass.put(className, module.artifactId());
            var lastDot = className.lastIndexOf('.');
            if (lastDot > 0) {
                ownersByPackage
                        .computeIfAbsent(className.substring(0, lastDot), key -> new LinkedHashSet<>())
                        .add(module.artifactId());
            }
        }
    }

    private static List<Path> sourcesOf(Module module) throws IOException {
        var sourceRoot = module.directory().resolve("src/main/java");
        if (!Files.isDirectory(sourceRoot)) {
            return List.of();
        }
        try (Stream<Path> files = Files.walk(sourceRoot)) {
            return files.filter(file -> file.toString().endsWith(".java")).toList();
        }
    }

    private static List<Path> pomsUnder(Path directory) throws IOException {
        try (Stream<Path> files = Files.walk(directory)) {
            return files.filter(file -> file.getFileName().toString().equals("pom.xml"))
                    .filter(file -> !file.toString().contains("/target/")
                            && !file.toString().contains("/dist/"))
                    .toList();
        }
    }

    // follows the Maven <parent> chain, not the folders: a module without a parent inherits nothing from the root pom
    private static Set<String> declaredWithParents(Path pom) {
        var declared = new LinkedHashSet<String>();
        for (var current = Optional.of(pom); current.isPresent(); current = parentPom(current.get())) {
            declared.addAll(declaredIn(parse(current.get())));
        }
        return declared;
    }

    private static Optional<Path> parentPom(Path pom) {
        for (var parent : children(parse(pom), "parent")) {
            var relativePath = childText(parent, "relativePath").orElse("../pom.xml");
            if (relativePath.isEmpty()) {
                return Optional.empty();
            }
            var candidate = pom.getParent().resolve(relativePath).normalize();
            if (Files.isDirectory(candidate)) {
                candidate = candidate.resolve("pom.xml");
            }
            // an external parent such as spring-boot-starter-parent does not match what sits at relativePath
            if (Files.exists(candidate)
                    && childText(parse(candidate), "artifactId").equals(childText(parent, "artifactId"))) {
                return Optional.of(candidate);
            }
            if (childText(parent, "groupId").orElse("").startsWith("tungnn.")) {
                throw new IllegalStateException("Cannot resolve the parent of " + pom + " at " + candidate);
            }
        }
        return Optional.empty();
    }

    private static List<String> declaredIn(Element project) {
        var declared = new ArrayList<String>();
        for (var dependencies : children(project, "dependencies")) {
            for (var dependency : children(dependencies, "dependency")) {
                var groupId = childText(dependency, "groupId").orElse("");
                var internal = groupId.startsWith("tungnn.") || groupId.equals("${project.groupId}");
                if (internal && !"test".equals(childText(dependency, "scope").orElse(""))) {
                    declared.add(childText(dependency, "artifactId").orElseThrow());
                }
            }
        }
        return declared;
    }

    private static Element parse(Path pom) {
        try {
            var factory = DocumentBuilderFactory.newInstance();
            return factory.newDocumentBuilder().parse(pom.toFile()).getDocumentElement();
        } catch (ParserConfigurationException | SAXException e) {
            throw new IllegalStateException("Cannot parse " + pom, e);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<Element> children(Element parent, String name) {
        var children = new ArrayList<Element>();
        for (Node node = parent.getFirstChild(); node != null; node = node.getNextSibling()) {
            if (node instanceof Element element && element.getTagName().equals(name)) {
                children.add(element);
            }
        }
        return children;
    }

    private static Optional<String> childText(Element parent, String name) {
        return children(parent, name).stream()
                .findFirst()
                .map(child -> child.getTextContent().strip());
    }
}
