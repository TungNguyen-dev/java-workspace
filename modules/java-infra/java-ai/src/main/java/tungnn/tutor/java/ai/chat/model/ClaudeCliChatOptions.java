package tungnn.tutor.java.ai.chat.model;

import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.model.tool.DefaultToolCallingChatOptions;
import org.springframework.ai.model.tool.ToolCallingChatOptions;
import org.springframework.ai.tool.ToolCallback;

public class ClaudeCliChatOptions extends DefaultToolCallingChatOptions {

    private final String effort;
    private final Duration timeout;
    private final Integer maxToolRounds;

    protected ClaudeCliChatOptions(
            List<ToolCallback> toolCallbacks,
            Map<String, Object> toolContext,
            String model,
            Integer maxTokens,
            Double temperature,
            String effort,
            Duration timeout,
            Integer maxToolRounds) {
        super(toolCallbacks, toolContext, model, null, maxTokens, null, null, temperature, null, null);
        this.effort = effort;
        this.timeout = timeout;
        this.maxToolRounds = maxToolRounds;
    }

    public static Builder builder() {
        return new Builder();
    }

    public String getEffort() {
        return effort;
    }

    public Duration getTimeout() {
        return timeout;
    }

    public Integer getMaxToolRounds() {
        return maxToolRounds;
    }

    @Override
    public Builder mutate() {
        return builder()
                .model(getModel())
                .maxTokens(getMaxTokens())
                .temperature(getTemperature())
                .toolCallbacks(getToolCallbacks())
                .toolContext(getToolContext())
                .effort(effort)
                .timeout(timeout)
                .maxToolRounds(maxToolRounds);
    }

    public static class Builder extends DefaultToolCallingChatOptions.Builder<Builder> {
        private String effort;
        private Duration timeout;
        private Integer maxToolRounds;

        public Builder effort(String effort) {
            this.effort = effort;
            return this;
        }

        public Builder timeout(Duration timeout) {
            this.timeout = timeout;
            return this;
        }

        public Builder maxToolRounds(Integer maxToolRounds) {
            this.maxToolRounds = maxToolRounds;
            return this;
        }

        @Override
        public Builder combineWith(ChatOptions.Builder<?> other) {
            super.combineWith(other);
            if (other instanceof Builder that) {
                if (that.effort != null) {
                    this.effort = that.effort;
                }
                if (that.timeout != null) {
                    this.timeout = that.timeout;
                }
                if (that.maxToolRounds != null) {
                    this.maxToolRounds = that.maxToolRounds;
                }
            }
            return this;
        }

        @Override
        public ToolCallingChatOptions build() {
            return new ClaudeCliChatOptions(
                    toolCallbacks, toolContext, model, maxTokens, temperature, effort, timeout, maxToolRounds);
        }
    }
}
