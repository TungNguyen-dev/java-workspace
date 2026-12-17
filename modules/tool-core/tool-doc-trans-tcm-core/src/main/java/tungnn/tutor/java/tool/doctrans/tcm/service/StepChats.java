package tungnn.tutor.java.tool.doctrans.tcm.service;

import java.util.Arrays;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.UnaryOperator;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import tungnn.tutor.java.ai.chat.ChatUsage;
import tungnn.tutor.java.ai.chat.ConfiguredChat;
import tungnn.tutor.java.ai.chat.LlmChatUtils;
import tungnn.tutor.java.ai.chat.MeteringChat;
import tungnn.tutor.java.ai.chat.cache.CacheMode;
import tungnn.tutor.java.ai.chat.cache.CachingTextChat;
import tungnn.tutor.java.ai.chat.cache.ChatCache;
import tungnn.tutor.java.ai.config.LlmSpec;
import tungnn.tutor.java.tool.doctrans.tcm.core.ChatSpecUtils;
import tungnn.tutor.java.tool.doctrans.tcm.core.StepId;

public final class StepChats {

    private static final Logger LOGGER = LoggerFactory.getLogger(StepChats.class);

    private final Function<StepId, ConfiguredChat> factory;
    private final Predicate<StepId> claudeLookup;
    private final Function<StepId, String> specKeys;
    private final Map<StepId, ConfiguredChat> created;
    private final Map<StepId, ChatUsage> usages;
    private final Map<StepId, ConfiguredChat> cached = new ConcurrentHashMap<>();
    private final ChatCache cache;
    private final CacheMode cacheMode;

    private StepChats(
            Function<StepId, ConfiguredChat> factory,
            Predicate<StepId> claudeLookup,
            Function<StepId, String> specKeys) {
        this.factory = Objects.requireNonNull(factory, "factory must not be null");
        this.claudeLookup = claudeLookup;
        this.specKeys = specKeys;
        this.created = new ConcurrentHashMap<>();
        this.usages = new ConcurrentHashMap<>();
        this.cache = null;
        this.cacheMode = CacheMode.OFF;
    }

    private StepChats(StepChats source, ChatCache cache, CacheMode cacheMode) {
        this.factory = source.factory;
        this.claudeLookup = source.claudeLookup;
        this.specKeys = source.specKeys;
        this.created = source.created;
        this.usages = source.usages;
        this.cache = cache;
        this.cacheMode = cacheMode;
    }

    public static StepChats of(Function<StepId, ConfiguredChat> factory) {
        return new StepChats(factory, null, null);
    }

    public static StepChats of(Map<StepId, LlmSpec> specs, UnaryOperator<String> env) {
        Objects.requireNonNull(specs, "specs must not be null");
        return new StepChats(
                step -> {
                    var spec = specs.get(step);
                    if (spec == null) {
                        throw new IllegalArgumentException("No LLM configured for step " + step.cliName());
                    }
                    LOGGER.info("[{}] using LLM {}", step.cliName(), spec);
                    return ChatSpecUtils.create(spec, env);
                },
                step -> specs.get(step) != null && specs.get(step).isClaude(),
                step -> specs.get(step) == null ? "" : LlmChatUtils.specKey(specs.get(step), env));
    }

    public StepChats withCache(ChatCache cache, CacheMode mode) {
        Objects.requireNonNull(cache, "cache must not be null");
        Objects.requireNonNull(mode, "mode must not be null");
        // chats and usage counters stay shared with this instance, only the cache and its hit counters
        // are new
        return new StepChats(this, cache, mode);
    }

    public StepChats withFreshUsage() {
        var fresh = new StepChats(factory, claudeLookup, specKeys);
        return cache == null ? fresh : fresh.withCache(cache, cacheMode);
    }

    public Optional<String> modelKey(StepId step) {
        var chat = meteredFor(step);
        // without a label two models cannot be told apart, so the step must not be cached
        return chat == null || chat.label() == null ? Optional.empty() : Optional.of(modelKeyOf(step, chat));
    }

    private String modelKeyOf(StepId step, ConfiguredChat chat) {
        return specKeys == null ? chat.label() : specKeys.apply(step) + "|" + chat.label();
    }

    public String cacheLine(StepId step) {
        var chat = cached.get(step);
        if (chat == null || !(chat.chat() instanceof CachingTextChat caching)) {
            return null;
        }
        return caching.hits() + caching.misses() == 0
                ? null
                : "LLM answers: %d from the cache, %d new".formatted(caching.hits(), caching.misses());
    }

    public boolean usesClaude(StepId step) {
        Objects.requireNonNull(step, "step must not be null");
        if (claudeLookup != null) {
            return claudeLookup.test(step);
        }
        var chat = forStep(step);
        return chat != null && chat.claude();
    }

    public String usageLine(StepId step) {
        var chat = created.get(step);
        var usage = usages.get(step);
        if (chat == null || usage == null || usage.calls() == 0) {
            return null;
        }
        var name = chat.label() == null ? step.cliName() : "%s (%s)".formatted(step.cliName(), chat.label());
        return usage.render(name);
    }

    public List<String> usageLines() {
        return Arrays.stream(StepId.values())
                .map(this::usageLine)
                .filter(Objects::nonNull)
                .toList();
    }

    public ChatUsage totalUsage() {
        var total = new ChatUsage();
        usages.values().forEach(total::add);
        return total;
    }

    public String usageTotal() {
        var total = totalUsage();
        return total.calls() == 0 ? null : total.render("total");
    }

    public ConfiguredChat forStep(StepId step) {
        Objects.requireNonNull(step, "step must not be null");
        var chat = meteredFor(step);
        if (chat == null || cache == null || cacheMode == CacheMode.OFF || chat.label() == null) {
            return chat;
        }
        var modelKey = modelKeyOf(step, chat);
        // the cache wraps the meter, so an answer served from the cache is not counted as an LLM call
        return cached.computeIfAbsent(
                step,
                s -> new ConfiguredChat(
                        new CachingTextChat(chat.chat(), cache, cacheMode, s.cacheNamespace(), modelKey),
                        chat.maxConcurrency(),
                        chat.claude(),
                        chat.label()));
    }

    private ConfiguredChat meteredFor(StepId step) {
        return created.computeIfAbsent(step, s -> {
            var raw = factory.apply(s);
            if (raw == null) {
                return null;
            }
            var usage = usages.computeIfAbsent(s, key -> new ChatUsage());
            return new ConfiguredChat(
                    new MeteringChat(raw.chat(), usage), raw.maxConcurrency(), raw.claude(), raw.label());
        });
    }
}
