package tungnn.tutor.java.ai.usage;

import java.time.Duration;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import tungnn.tutor.java.ai.usage.ProviderResult.Status;
import tungnn.tutor.java.ai.usage.model.UsageQuery;
import tungnn.tutor.java.ai.usage.spi.UsageContext;
import tungnn.tutor.java.ai.usage.spi.UsageException;
import tungnn.tutor.java.ai.usage.spi.UsageProvider;

public final class UsageService {

    private final List<UsageProvider> providers;

    public UsageService(List<UsageProvider> providers) {
        this.providers = providers.stream()
                .sorted(Comparator.comparing(UsageProvider::id))
                .toList();
    }

    public static UsageService loadInstalled() {
        // The explicit loader matters: inside a pf4j plugin the context loader is the host's and cannot see the
        // services file shipped in the plugin
        var loader = UsageProvider.class.getClassLoader();
        var found = new ArrayList<UsageProvider>();
        ServiceLoader.load(UsageProvider.class, loader).forEach(found::add);
        return new UsageService(found);
    }

    public List<UsageProvider> providers() {
        return providers;
    }

    public List<String> providerIds() {
        return providers.stream().map(UsageProvider::id).toList();
    }

    public UsageReport fetch(UsageQuery query, UsageContext ctx, Set<String> providerIds) {
        var wanted = providerIds == null
                ? Set.<String>of()
                : providerIds.stream()
                        .map(id -> id.toLowerCase(Locale.ROOT))
                        .collect(java.util.stream.Collectors.toSet());
        var selected = providers.stream()
                .filter(p -> wanted.isEmpty() || wanted.contains(p.id().toLowerCase(Locale.ROOT)))
                .toList();
        var unknown = wanted.stream()
                .filter(id -> providers.stream()
                        .noneMatch(p -> p.id().toLowerCase(Locale.ROOT).equals(id)))
                .sorted()
                .toList();
        var contextLoader = Thread.currentThread().getContextClassLoader();
        try (var executor = Executors.newVirtualThreadPerTaskExecutor()) {
            var futures = new ArrayList<Future<ProviderResult>>();
            for (var provider : selected) {
                futures.add(executor.submit(() -> {
                    Thread.currentThread().setContextClassLoader(contextLoader);
                    return run(provider, query, ctx);
                }));
            }
            var results = new ArrayList<ProviderResult>();
            for (int i = 0; i < selected.size(); i++) {
                results.add(await(selected.get(i), futures.get(i), ctx.timeout()));
            }
            for (var id : unknown) {
                results.add(new ProviderResult(
                        id,
                        Status.ERROR,
                        null,
                        "Unknown provider '%s' (installed: %s)".formatted(id, providerIds()),
                        Duration.ZERO));
            }
            return new UsageReport(query, results);
        }
    }

    private static ProviderResult run(UsageProvider provider, UsageQuery query, UsageContext ctx) {
        var started = System.nanoTime();
        try {
            if (!provider.isConfigured(ctx)) {
                return new ProviderResult(
                        provider.id(), Status.NOT_CONFIGURED, null, provider.configHint(), elapsed(started));
            }
            var snapshot = provider.fetch(query, ctx);
            return new ProviderResult(provider.id(), Status.OK, snapshot, null, elapsed(started));
        } catch (UsageException | RuntimeException e) {
            return new ProviderResult(provider.id(), Status.ERROR, null, describe(e), elapsed(started));
        }
    }

    private static ProviderResult await(UsageProvider provider, Future<ProviderResult> future, Duration timeout) {
        var started = System.nanoTime();
        try {
            return future.get(timeout.toMillis(), TimeUnit.MILLISECONDS);
        } catch (TimeoutException e) {
            future.cancel(true);
            return new ProviderResult(
                    provider.id(),
                    Status.ERROR,
                    null,
                    "Timed out after " + timeout.toSeconds() + "s",
                    elapsed(started));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            future.cancel(true);
            return new ProviderResult(provider.id(), Status.ERROR, null, "Interrupted", elapsed(started));
        } catch (ExecutionException e) {
            return new ProviderResult(provider.id(), Status.ERROR, null, describe(e.getCause()), elapsed(started));
        }
    }

    private static String describe(Throwable error) {
        var message = error.getMessage();
        return message == null || message.isBlank() ? error.getClass().getSimpleName() : message;
    }

    private static Duration elapsed(long startedNanos) {
        return Duration.ofNanos(System.nanoTime() - startedNanos);
    }
}
