package tungnn.tutor.java.spring.vault;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.vault.VaultContainer;
import tungnn.tutor.java.spring.vault.interfaces.SecretController;

// names no real shell exports, since environment variables win over Vault by design
@SpringBootTest(properties = "demo.secret-names=VAULT_DEMO_ONLY,VAULT_DEMO_ABSENT")
@Testcontainers
class VaultDemoTest {

    private static final String TOKEN = "test-root-token";

    @Container
    static VaultContainer<?> vault = new VaultContainer<>("hashicorp/vault:1.20")
            .withVaultToken(TOKEN)
            .withInitCommand("kv put secret/java-workspace VAULT_DEMO_ONLY=sk-test-123456");

    @DynamicPropertySource
    static void vaultProperties(DynamicPropertyRegistry registry) {
        registry.add("demo.vault.uri", vault::getHttpHostAddress);
        registry.add("demo.vault.token", () -> TOKEN);
    }

    @Autowired
    SecretController controller;

    @Test
    void shouldLoadTheSharedSecretIntoTheEnvironment() {
        var secrets = controller.secrets();

        assertThat(secrets.get("VAULT_DEMO_ONLY")).satisfies(view -> {
            assertThat(view.present()).isTrue();
            assertThat(view.masked()).isEqualTo("sk-***56");
            assertThat(view.source()).isEqualTo("vault:secret/java-workspace");
        });
        assertThat(secrets.get("VAULT_DEMO_ABSENT").present()).isFalse();
    }

    @Test
    void shouldWriteAndReadThroughTheVaultTemplate() {
        controller.write("greeting", "hello");

        assertThat(controller.read("greeting")).containsEntry("value", "hello");
    }
}
