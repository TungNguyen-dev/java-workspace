package tungnn.tutor.java.tool.hub.app.ui;

import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import tungnn.tutor.java.tool.hub.api.Experimental;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.app.config.HubProperties;
import tungnn.tutor.java.tool.hub.core.ToolRegistry;
import tungnn.tutor.java.tool.hub.core.pipeline.PipelineTool;
import tungnn.tutor.java.tool.hub.core.view.FieldView;
import tungnn.tutor.java.tool.hub.core.view.FieldViewFactory;

@Component
public class ToolCatalog {
    private static final Logger log = LoggerFactory.getLogger(ToolCatalog.class);
    private final ToolRegistry registry;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();

    private record Cached(ToolExtension extension, ToolView view) {}

    private final boolean showExperimental;
    private final List<String> categoryOrder;
    private final List<String> toolOrder;

    @Autowired
    public ToolCatalog(ToolRegistry registry, HubProperties props) {
        this(
                registry,
                props.showExperimental(),
                props.sidebar().categories(),
                props.sidebar().tools());
    }

    ToolCatalog(ToolRegistry registry, boolean showExperimental, List<String> categoryOrder, List<String> toolOrder) {
        this.registry = registry;
        this.showExperimental = showExperimental;
        this.categoryOrder = categoryOrder.stream().map(ToolCatalog::key).toList();
        this.toolOrder = toolOrder.stream().map(ToolCatalog::key).toList();
    }

    public static ToolView toView(ToolExtension ext) {
        List<FieldView> fields = FieldViewFactory.of(ext.params());
        return new ToolView(
                ext.descriptor(), LayoutResolver.resolve(ext.descriptor().layout(), fields), fields);
    }

    public Optional<ToolView> view(ToolExtension ext) {
        if (!showExperimental && ext.getClass().isAnnotationPresent(Experimental.class)) {
            return Optional.empty();
        }
        String id;
        try {
            id = ext.descriptor().id();
        } catch (Throwable t) {
            log.error("Unable to read the descriptor of tool {}", ext.getClass().getName(), t);
            return Optional.empty();
        }
        // A pipeline takes its fields from other plugins, so its view goes stale when they change
        boolean cacheable = !(ext instanceof PipelineTool);
        Cached cached = cacheable ? cache.get(id) : null;
        if (cached != null && cached.extension() == ext) return Optional.ofNullable(cached.view());
        ToolView view = null;
        try {
            view = toView(ext);
        } catch (Throwable t) {
            log.error("Tool {} cannot be displayed and is hidden from the UI", id, t);
        }
        if (cacheable) cache.put(id, new Cached(ext, view));
        return Optional.ofNullable(view);
    }

    public boolean isHiddenAsExperimental(String id) {
        return !showExperimental
                && registry.entry(id)
                        .map(e -> e.extension().getClass().isAnnotationPresent(Experimental.class))
                        .orElse(false);
    }

    public Optional<ToolView> find(String id) {
        return registry.entry(id).flatMap(e -> view(e.extension()));
    }

    public Map<String, List<ToolView>> grouped() {
        List<ToolView> views = registry.all().stream()
                .map(this::view)
                .flatMap(Optional::stream)
                .sorted(Comparator.comparingInt((ToolView v) -> rank(toolOrder, key(v.id())))
                        .thenComparing(ToolView::name, String.CASE_INSENSITIVE_ORDER))
                .toList();
        cache.values().removeIf(c -> !registry.all().contains(c.extension()));
        Map<String, List<ToolView>> byCategory = new LinkedHashMap<>();
        views.stream()
                .map(ToolView::category)
                .distinct()
                .sorted(Comparator.comparingInt((String c) -> rank(categoryOrder, key(c)))
                        .thenComparing(String.CASE_INSENSITIVE_ORDER))
                .forEach(category -> byCategory.put(
                        category,
                        views.stream()
                                .filter(v -> v.category().equals(category))
                                .toList()));
        return byCategory;
    }

    private static int rank(List<String> order, String id) {
        int index = order.indexOf(id);
        return index < 0 ? Integer.MAX_VALUE : index;
    }

    private static String key(String category) {
        return category.strip().toLowerCase(Locale.ROOT);
    }
}
