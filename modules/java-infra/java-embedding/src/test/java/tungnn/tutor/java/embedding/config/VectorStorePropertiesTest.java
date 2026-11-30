package tungnn.tutor.java.embedding.config;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Map;
import org.junit.jupiter.api.Test;

class VectorStorePropertiesTest {
    @Test
    void shouldApplyDefaultsAvoidingThePortOfVllm() {
        var properties = VectorStoreProperties.defaults();

        assertThat(properties.baseUrl()).isEqualTo("http://localhost:8001");
        assertThat(properties.tenant()).isEqualTo("default_tenant");
        assertThat(properties.database()).isEqualTo("default_database");
        assertThat(properties.collection()).isEqualTo("java-embedding");
    }

    @Test
    void shouldReadChromaEnv() {
        var env = Map.of("CHROMA_BASE_URL", "http://chroma:9000", "CHROMA_COLLECTION", "docs");
        var properties = VectorStoreProperties.fromEnv(env::get);

        assertThat(properties.baseUrl()).isEqualTo("http://chroma:9000");
        assertThat(properties.collection()).isEqualTo("docs");
        assertThat(properties.withCollection("other").collection()).isEqualTo("other");
    }
}
