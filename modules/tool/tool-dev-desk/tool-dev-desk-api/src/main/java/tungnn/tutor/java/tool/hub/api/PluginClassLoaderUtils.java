package tungnn.tutor.java.tool.hub.api;

public final class PluginClassLoaderUtils {

    private PluginClassLoaderUtils() {
        throw new UnsupportedOperationException("Utility class");
    }

    public static <T> T withPluginClassLoader(Class<?> pluginClass, Task<T> task) throws ToolException {
        Thread thread = Thread.currentThread();
        ClassLoader previous = thread.getContextClassLoader();
        thread.setContextClassLoader(pluginClass.getClassLoader());
        try {
            return task.run();
        } catch (ToolException e) {
            throw e;
        } catch (Exception e) {
            throw new ToolException("Tool failed: " + rootMessage(e), e);
        } catch (LinkageError e) {
            throw new ToolException("Library compatibility error in plugin: " + rootMessage(e), e);
        } finally {
            thread.setContextClassLoader(previous);
        }
    }

    private static String rootMessage(Throwable error) {
        Throwable root = error;
        while (root.getCause() != null && root.getCause() != root) root = root.getCause();
        String message = root.getMessage();
        return root.getClass().getSimpleName() + (message == null || message.isBlank() ? "" : ": " + message);
    }

    @FunctionalInterface
    public interface Task<T> {
        T run() throws Exception;
    }
}
