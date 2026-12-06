package tungnn.tutor.java.ai.client;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import tungnn.tutor.java.ai.config.LlmProvider;
import tungnn.tutor.java.ai.util.LlmClientUtils;
import tungnn.tutor.java.ai.util.LlmOutputUtils;

@EnabledIfEnvironmentVariable(named = "LLM_LIVE_TEST", matches = "true")
class LlmClientLiveIT {
    private static void assertAnswers(LlmProvider provider) {
        var answer = LlmClientUtils.fromEnv(provider).chat("Reply with exactly one word: pong");
        assertThat(LlmOutputUtils.clean(answer)).isNotBlank();
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "GEMINI_API_KEY", matches = ".+")
    void googleGenAi() {
        assertAnswers(LlmProvider.GOOGLE_GENAI);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "OPENAI_API_KEY", matches = ".+")
    void openAi() {
        assertAnswers(LlmProvider.OPENAI);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "ANTHROPIC_API_KEY", matches = ".+")
    void anthropic() {
        assertAnswers(LlmProvider.ANTHROPIC);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "DEEPSEEK_API_KEY", matches = ".+")
    void deepSeek() {
        assertAnswers(LlmProvider.DEEPSEEK);
    }

    @Test
    @EnabledIfEnvironmentVariable(named = "OLLAMA_MODEL", matches = ".+")
    void ollama() {
        assertAnswers(LlmProvider.OLLAMA);
    }

    @Test
    void claudeCliRemembersEarlierTurns() {
        var chat = tungnn.tutor.java.ai.util.SessionUtils.chat(
                LlmClientUtils.create(LlmProvider.CLAUDE_CLI, "haiku", System::getenv),
                tungnn.tutor.java.ai.util.SessionUtils.inMemoryService(),
                "live-cli");

        chat.chat("My name is Zorblax. Reply with one word: ok");
        var answer = chat.chat("What is my name? Reply with the name only.");

        assertThat(answer).contains("Zorblax");
    }

    @Test
    void claudeCliStreamsText() {
        var client = LlmClientUtils.create(LlmProvider.CLAUDE_CLI, "haiku", System::getenv);

        var chunks = client.stream(null, "Count from 1 to 5 separated by spaces").collectList().block();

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
        var client = LlmClientUtils.create(LlmProvider.CLAUDE_CLI, "haiku", System::getenv);

        var answer = client.chatClient()
                .prompt()
                .user("Use the add tool to compute 1234 + 4321 and reply with the number only.")
                .tools(new Calculator())
                .call()
                .content();

        assertThat(answer).contains("5555");
    }
}
