package tungnn.tutor.java.claude.cli;

import static org.assertj.core.api.Assertions.assertThat;

import com.anthropic.models.messages.Model;
import org.junit.jupiter.api.Test;

class ClaudeCliModeTest {
    @Test
    void shouldNameEachEngine() {
        assertThat(ClaudeCliMode.CHAT.engineName()).isEqualTo("claude-chat");
        assertThat(ClaudeCliMode.SESSION.engineName()).isEqualTo("claude-session");
        assertThat(ClaudeCliMode.SKILL.engineName()).isEqualTo("claude-skill");
    }

    @Test
    void shouldBuildOptionsFromAnSdkModel() {
        assertThat(ClaudeCliOptions.forModel(Model.CLAUDE_SONNET_5_5).model()).isEqualTo("claude-sonnet-5-5");
    }
}
