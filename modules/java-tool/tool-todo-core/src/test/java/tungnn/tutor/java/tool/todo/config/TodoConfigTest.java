package tungnn.tutor.java.tool.todo.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.nio.file.Path;
import java.util.Map;
import org.junit.jupiter.api.Test;

class TodoConfigTest {

    @Test
    void shouldReadTheEnvironmentAndApplyDefaults() {
        var config = TodoConfig.fromEnv(
                Map.of("TODO_VAULT_DIR", "vault", "TODO_EXCLUDES", " a, ,b ", "TODO_INBOX_NOTE", " "), null);

        assertThat(config.vaultDir()).isEqualTo(Path.of("vault").toAbsolutePath());
        assertThat(config.excludes()).containsExactly("a", "b");
        assertThat(config.inboxNote()).isEqualTo("Inbox.md");
    }

    @Test
    void shouldLetTheOverrideWinOverTheEnvironment() {
        var config = TodoConfig.fromEnv(Map.of("TODO_VAULT_DIR", "env"), "flag");

        assertThat(config.vaultDir()).isEqualTo(Path.of("flag").toAbsolutePath());
    }

    @Test
    void shouldRequireAVault() {
        assertThatThrownBy(() -> TodoConfig.fromEnv(Map.of(), null)).hasMessageContaining("TODO_VAULT_DIR");
    }
}
