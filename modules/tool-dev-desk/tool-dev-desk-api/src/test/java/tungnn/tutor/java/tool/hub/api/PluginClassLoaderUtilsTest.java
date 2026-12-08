package tungnn.tutor.java.tool.hub.api;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.io.IOException;
import java.net.URL;
import java.net.URLClassLoader;
import org.junit.jupiter.api.Test;

class PluginClassLoaderUtilsTest {

    @Test
    void shouldRunTheTaskWithThePluginClassLoaderAndRestoreThePreviousOne() throws Exception {
        var thread = Thread.currentThread();
        var original = thread.getContextClassLoader();
        try (var other = new URLClassLoader(new URL[0], original)) {
            thread.setContextClassLoader(other);

            var seen = PluginClassLoaderUtils.withPluginClassLoader(
                    PluginClassLoaderUtilsTest.class, thread::getContextClassLoader);

            assertThat(seen).isSameAs(PluginClassLoaderUtilsTest.class.getClassLoader());
            assertThat(thread.getContextClassLoader()).isSameAs(other);
        } finally {
            thread.setContextClassLoader(original);
        }
    }

    @Test
    void shouldPassAToolExceptionThrough() {
        var failure = new ToolException("bad input");

        assertThatThrownBy(() -> PluginClassLoaderUtils.withPluginClassLoader(getClass(), () -> {
                    throw failure;
                }))
                .isSameAs(failure);
    }

    @Test
    void shouldWrapOtherExceptionsWithTheRootCause() {
        assertThatThrownBy(() -> PluginClassLoaderUtils.withPluginClassLoader(getClass(), () -> {
                    throw new IllegalStateException("outer", new IOException("disk full"));
                }))
                .isInstanceOf(ToolException.class)
                .hasMessage("Tool failed: IOException: disk full");
    }

    @Test
    void shouldReportALinkageErrorAsALibraryProblem() {
        assertThatThrownBy(() -> PluginClassLoaderUtils.withPluginClassLoader(getClass(), () -> {
                    throw new NoClassDefFoundError("a/B");
                }))
                .isInstanceOf(ToolException.class)
                .hasMessage("Library compatibility error in plugin: NoClassDefFoundError: a/B");
    }
}
