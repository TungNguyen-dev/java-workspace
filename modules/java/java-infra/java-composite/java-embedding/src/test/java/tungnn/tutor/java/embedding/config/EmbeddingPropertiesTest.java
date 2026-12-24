package tungnn.tutor.java.embedding.config;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.Map;
import org.junit.jupiter.api.Test;

class EmbeddingPropertiesTest {
    @Test
    void shouldApplyDefaults() {
        var properties = EmbeddingProperties.defaults();

        assertThat(properties.provider()).isEqualTo(EmbeddingProvider.OLLAMA);
        assertThat(properties.baseUrl()).isEqualTo("http://localhost:11434");
        assertThat(properties.model()).isEqualTo("nomic-embed-text");
    }

    @Test
    void shouldFallBackToOllamaNativeBaseUrl() {
        var properties = EmbeddingProperties.fromEnv(Map.of("OLLAMA_NATIVE_BASE_URL", "http://ollama:11434")::get);

        assertThat(properties.baseUrl()).isEqualTo("http://ollama:11434");
    }

    @Test
    void shouldPreferEmbeddingBaseUrlAndModel() {
        var env = Map.of(
                "EMBEDDING_BASE_URL", "http://a:1",
                "OLLAMA_NATIVE_BASE_URL", "http://b:2",
                "EMBEDDING_MODEL", "bge-m3",
                "EMBEDDING_DIMENSIONS", "1024");
        var properties = EmbeddingProperties.fromEnv(env::get);

        assertThat(properties.baseUrl()).isEqualTo("http://a:1");
        assertThat(properties.model()).isEqualTo("bge-m3");
        assertThat(properties.dimensions()).isEqualTo(1024);
    }

    @Test
    void shouldRejectUnknownProvider() {
        assertThatThrownBy(() -> EmbeddingProperties.fromEnv(Map.of("EMBEDDING_PROVIDER", "nope")::get))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Unknown embedding provider");
    }

    @Test
    void shouldRejectNonPositiveDimensions() {
        assertThatThrownBy(() -> new EmbeddingProperties(null, null, null, 0, null))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
