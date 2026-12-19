package tungnn.tutor.java.tool.hub.plugin.llmchat;

import java.nio.file.Path;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.BiFunction;
import java.util.function.UnaryOperator;
import org.pf4j.Extension;
import org.springframework.ai.chat.client.advisor.api.Advisor;
import org.springframework.ai.session.SessionService;
import tungnn.tutor.java.ai.advisor.usage.ChatReply;
import tungnn.tutor.java.ai.advisor.usage.ChatUsageUtils;
import tungnn.tutor.java.ai.chat.LlmChatUtils;
import tungnn.tutor.java.ai.chat.LlmClientChat;
import tungnn.tutor.java.ai.chat.session.SessionUtils;
import tungnn.tutor.java.ai.client.LlmClient;
import tungnn.tutor.java.ai.client.LlmClientUtils;
import tungnn.tutor.java.ai.config.LlmSettings;
import tungnn.tutor.java.ai.config.source.LlmEnvConfig;
import tungnn.tutor.java.ai.provider.LlmModel;
import tungnn.tutor.java.ai.provider.LlmProvider;
import tungnn.tutor.java.tool.hub.api.LlmParamUtils;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.PluginClassLoaderUtils;
import tungnn.tutor.java.tool.hub.api.ToolContext;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolException;
import tungnn.tutor.java.tool.hub.api.ToolExtension;
import tungnn.tutor.java.tool.hub.api.ToolLayout;
import tungnn.tutor.java.tool.hub.api.ToolResult;

@Extension
public class LlmChatTool implements ToolExtension {

  private static final Duration CONVERSATION_TTL = Duration.ofHours(1);
  private static final int MAX_TURNS = 20;
  private static final int KEEP_TURNS = 10;

  private final BiFunction<LlmSettings, UnaryOperator<String>, LlmClient> clientFactory;
  private final Map<String, LlmClient> clients = new ConcurrentHashMap<>();
  private final SessionService sessions = SessionUtils.inMemoryService(CONVERSATION_TTL);
  private final List<Advisor> advisors =
      SessionUtils.windowAdvisors(sessions, MAX_TURNS, KEEP_TURNS);
  private volatile LlmEnvConfig config;

  public LlmChatTool() {
    this(LlmClientUtils::create);
  }

  LlmChatTool(BiFunction<LlmSettings, UnaryOperator<String>, LlmClient> clientFactory) {
    this.clientFactory = clientFactory;
  }

  @Override
  public void init(ToolContext ctx) {
    if (ctx != null && ctx.dataDir() != null) {
      var dir = ctx.dataDir().toAbsolutePath();
      // The parent is the hub data root, so one llm.properties there serves every plugin
      config = LlmEnvConfig.of(dir, dir.getParent());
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
    var defaults = config().defaultSettingsOrNull(LlmParamUtils.ENV_DEFAULT_PREFIX);
    var params = new ArrayList<ParamSpec>();
    params.addAll(
        LlmParamUtils.specs(
            "",
            "LLM",
            true,
            LlmProvider.modelKeysByProvider(true),
            LlmModel.effortKeysByModel(),
            defaults == null ? null : defaults.provider().cliName(),
            defaults == null ? null : defaults.model().key(),
            null));
    params.add(new ParamSpec("system", "text", false, "System prompt"));
    params.add(new ParamSpec("message", "text", true, "Message"));
    params.add(
        new ParamSpec(
            "conversation",
            "string",
            false,
            "Conversation",
            null,
            "Messages with the same name continue one conversation, kept in memory for 1 hour",
            ParamSpec.ADVANCED));
    params.add(
        new ParamSpec(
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
    var settings = settingsOf(in);
    return PluginClassLoaderUtils.withPluginClassLoader(
        LlmChatTool.class,
        () -> {
          var client = clientFor(settings);
          ChatReply reply;
          if (conversation == null) {
            reply = ChatUsageUtils.replyOf(client.chatResponse(system, message));
          } else {
            var chat = SessionUtils.chat(client, sessions, advisors, conversation);
            if (Boolean.TRUE.equals(in.get("reset"))) {
              chat.clear();
            }
            reply = ChatUsageUtils.replyOf(chat.chatResponse(system, message));
          }
          return new ToolResult(true, reply.text(), describe(settings, reply));
        });
  }

  private LlmClient clientFor(LlmSettings settings) throws ToolException {
    var env = config().lookup();
    try {
      return clients.computeIfAbsent(
          LlmChatUtils.specKey(settings, env), key -> clientFactory.apply(settings, env));
    } catch (IllegalArgumentException | IllegalStateException e) {
      throw new ToolException(
          "Incomplete LLM configuration: " + e.getMessage() + ". " + config().configHint(), e);
    }
  }

  private LlmSettings settingsOf(Map<String, Object> in) throws ToolException {
    var values = LlmParamUtils.values(in, "");
    try {
      return config()
          .requireSettings(
              LlmParamUtils.ENV_DEFAULT_PREFIX, values[0], values[1], values[2], values[3]);
    } catch (IllegalArgumentException e) {
      throw new ToolException("Invalid LLM: " + e.getMessage(), e);
    }
  }

  private static String describe(LlmSettings settings, ChatReply reply) {
    var text = new StringBuilder(settings.toString());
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

  private LlmEnvConfig config() {
    var current = config;
    if (current == null) {
      current = LlmEnvConfig.of(Path.of(System.getProperty("java.io.tmpdir"), "llm-chat"));
      config = current;
    }
    return current;
  }
}
