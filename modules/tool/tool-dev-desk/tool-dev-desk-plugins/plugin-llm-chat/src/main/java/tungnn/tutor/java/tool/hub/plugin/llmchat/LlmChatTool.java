package tungnn.tutor.java.tool.hub.plugin.llmchat;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.pf4j.Extension;
import tungnn.tutor.java.tool.hub.api.LlmParamUtils;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.PluginClassLoaderUtils;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;
import tungnn.tutor.java.tool.llm.LlmCatalogUtils;
import tungnn.tutor.java.tool.llm.LlmChat;
import tungnn.tutor.java.tool.llm.LlmChatService;
import tungnn.tutor.java.tool.llm.LlmChoice;
import tungnn.tutor.java.tool.llm.LlmEnv;
import tungnn.tutor.java.tool.llm.LlmReply;

@Extension
public class LlmChatTool implements ToolExtension {

    private final LlmChatService chats;
    private volatile LlmEnv config;

    public LlmChatTool() {
        this(new LlmChatService());
    }

    LlmChatTool(LlmChatService chats) {
        this.chats = chats;
    }

    @Override
    public void init(ToolContext ctx) {
        if (ctx != null && ctx.dataDir() != null) {
            var dir = ctx.dataDir().toAbsolutePath();
            // The parent is the hub data root, so one llm.properties there serves every plugin
            config = LlmEnv.of(dir, dir.getParent());
        }
    }

    @Override
    public ToolDescriptor descriptor() {
        return new ToolDescriptor(
                "llm-chat",
                "LLM Chat",
                "Chat with an LLM chosen by provider, model and effort, optionally over several turns",
                "ai",
                ToolLayout.TRANSFORM);
    }

    @Override
    public List<ParamSpec> params() {
        var defaults = config().defaultChoiceOrNull(LlmParamUtils.ENV_DEFAULT_PREFIX);
        var params = new ArrayList<ParamSpec>();
        params.addAll(LlmParamUtils.specs(
                "",
                "LLM",
                true,
                LlmCatalogUtils.modelKeysByProvider(true),
                LlmCatalogUtils.effortKeysByModel(),
                defaults == null ? null : defaults.provider(),
                defaults == null ? null : defaults.model(),
                null));
        params.add(new ParamSpec("system", "text", false, "System prompt"));
        params.add(new ParamSpec("message", "text", true, "Message"));
        params.add(new ParamSpec(
                "conversation",
                "string",
                false,
                "Conversation",
                null,
                "Messages with the same name continue one conversation, kept in memory for 1 hour",
                ParamSpec.ADVANCED));
        params.add(new ParamSpec(
                "reset",
                "boolean",
                false,
                "Reset conversation",
                "false",
                "Forget the earlier turns of the conversation before sending",
                ParamSpec.ADVANCED));
        return params;
    }

    @Override
    public ToolResult execute(ToolContext ctx, Map<String, Object> in) throws ToolException {
        var message = text(in.get("message"));
        if (message == null) {
            throw new ToolException("Please type a message.");
        }
        var system = text(in.get("system"));
        var conversation = text(in.get("conversation"));
        var choice = choiceOf(in);
        return PluginClassLoaderUtils.withPluginClassLoader(LlmChatTool.class, () -> {
            var reply = chatFor(choice).reply(system, message, conversation, Boolean.TRUE.equals(in.get("reset")));
            return new ToolResult(true, reply.text(), describe(choice, reply));
        });
    }

    private LlmChat chatFor(LlmChoice choice) throws ToolException {
        try {
            return chats.open(choice, config());
        } catch (IllegalArgumentException | IllegalStateException e) {
            throw new ToolException(
                    "Incomplete LLM configuration: " + e.getMessage() + ". " + config().configHint(), e);
        }
    }

    private LlmChoice choiceOf(Map<String, Object> in) throws ToolException {
        var values = LlmParamUtils.values(in, "");
        try {
            return config().requireChoice(LlmParamUtils.ENV_DEFAULT_PREFIX, values[0], values[1], values[2], values[3]);
        } catch (IllegalArgumentException e) {
            throw new ToolException("Invalid LLM: " + e.getMessage(), e);
        }
    }

    private static String describe(LlmChoice choice, LlmReply reply) {
        var text = new StringBuilder(choice.toString());
        if (reply.hasTokens()) {
            text.append(", tokens in/out: ")
                    .append(reply.inputTokens() == null ? "?" : reply.inputTokens())
                    .append('/')
                    .append(reply.outputTokens() == null ? "?" : reply.outputTokens());
        }
        if (reply.costUsd() != null) {
            text.append(", cost: $").append(String.format("%.4f", reply.costUsd()));
        }
        return text.toString();
    }

    private static String text(Object value) {
        if (value == null) {
            return null;
        }
        var text = value.toString();
        return text.isBlank() ? null : text.strip();
    }

    private LlmEnv config() {
        var current = config;
        if (current == null) {
            current = LlmEnv.of(Path.of(System.getProperty("java.io.tmpdir"), "llm-chat"));
            config = current;
        }
        return current;
    }
}
