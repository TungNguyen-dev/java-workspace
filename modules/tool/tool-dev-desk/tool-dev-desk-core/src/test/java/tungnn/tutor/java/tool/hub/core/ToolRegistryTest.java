package tungnn.tutor.java.tool.hub.core;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.Test;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolResult;

class ToolRegistryTest {
    private static final ToolContext CONTEXT = new ToolContext() {
        @Override
        public Logger logger() {
            return LoggerFactory.getLogger("test");
        }

        @Override
        public Path dataDir() {
            return Path.of("data");
        }
    };

    private static ToolExtension tool(String id) {
        return new ToolExtension() {
            @Override
            public ToolDescriptor descriptor() {
                return new ToolDescriptor(id, id, "d", "c");
            }

            @Override
            public List<ParamSpec> params() {
                return List.of();
            }

            @Override
            public ToolResult execute(ToolContext ctx, Map<String, Object> input) {
                return ToolResult.ok(id);
            }
        };
    }

    @Test
    void notifiesListenersOnRegisterAndUnregister() {
        var registry = new ToolRegistry();
        var calls = new AtomicInteger();
        registry.addChangeListener(calls::incrementAndGet);

        registry.register("p", tool("a"), CONTEXT);
        registry.unregisterPlugin("p");

        assertEquals(2, calls.get());
    }

    @Test
    void aFailingListenerDoesNotBreakRegistrationOrOtherListeners() {
        var registry = new ToolRegistry();
        var calls = new AtomicInteger();
        registry.addChangeListener(() -> {
            throw new IllegalStateException("boom");
        });
        registry.addChangeListener(calls::incrementAndGet);

        registry.register("p", tool("a"), CONTEXT);

        assertEquals(1, calls.get());
        assertEquals(1, registry.all().size());
    }
}
