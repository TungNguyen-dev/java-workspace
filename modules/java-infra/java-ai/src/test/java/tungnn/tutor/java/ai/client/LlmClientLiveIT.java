package tungnn.tutor.java.ai.client;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tungnn.tutor.java.ai.chat.LlmOutputUtils;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.config.LlmSpec;

@EnabledIfEnvironmentVariable(named = "LLM_LIVE_TEST", matches = "true")
class LlmClientLiveIT {
    private static void assertAnswers(String spec) {
        var answer =
                LlmClientUtils.create(LlmSpec.parse(spec), System::getenv).chat("Reply with exactly one word: pong");
        assertThat(LlmOutputUtils.clean(answer)).isNotBlank();
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY", matches = ".+")
    void googleGenAi() {
        assertAnswers("google-genai:gemini-3.8-flash");
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
    void openAi() {
        assertAnswers("openai:gpt-4o-mini");
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "ANTHROPIC_API_KEY", matches = ".+")
    void anthropic() {
        assertAnswers("anthropic:claude-sonnet-5-5");
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "DEEPSEEK_API_KEY", matches = ".+")
    void deepSeek() {
        assertAnswers("deepseek:deepseek-flash");
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "OLLAMA_NATIVE_BASE_URL", matches = ".+")
    void ollama() {
        assertAnswers("ollama:qwen2.5:3b");
    }

    @Test
    void claudeCliRemembersEarlierTurns() {
        var chat = tungnn.tutor.java.ai.session.SessionUtils.chat(
                LlmClientUtils.create(LlmProvider.CLAUDE_CHAT, "haiku", System::getenv),
                tungnn.tutor.java.ai.session.SessionUtils.inMemoryService(),
                "live-cli");

        chat.chat("My name is Zorblax. Reply with one word: ok");
        var answer = chat.chat("What is my name? Reply with the name only.");

        assertThat(answer).contains("Zorblax");
    }

    @Test
    void claudeCliStreamsText() {
        var client = LlmClientUtils.create(LlmProvider.CLAUDE_CHAT, "haiku", System::getenv);

        var chunks = client.stream(null, "Count from 1 to 5 separated by spaces")
                .collectList()
                .block();

        assertThat(chunks).isNotEmpty();
        assertThat(String.join("", chunks)).contains("5");
    }

    public static class Calculator {
        @org.springframework.ai.tool.annotation.Tool(description = "Adds two integers")
        public int add(int a, int b) {
            return a + b;
        }
    }

    @Test
    void claudeCliCallsJavaTools() {
        var client = LlmClientUtils.create(LlmProvider.CLAUDE_CHAT, "haiku", System::getenv);

        var answer = client.chatClient()
                .prompt()
                .user("Use the add tool to compute 1234 + 4321 and reply with the number only.")
                .tools(new Calculator())
                .call()
                .content();

        assertThat(answer).contains("5555");
    }
}
