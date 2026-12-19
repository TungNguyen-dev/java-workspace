package tungnn.tutor.java.tool.pricecompare.core.extract;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.ai.chat.client.LlmClient;

class LlmQueryNormalizerTest {

    @Test
    void shouldBuildAQueryFromTheModelAnswer() {
        var client = mock(LlmClient.class);
        when(client.entity(anyString(), eq("iphone 16 pro 256"), eq(LlmQuery.class)))
                .thenReturn(new LlmQuery("Apple", "iPhone 16 Pro", "256GB", List.of("iphone"), List.of("cu")));

        var query = new LlmQueryNormalizer(client).normalize("iphone 16 pro 256");

        assertThat(query.searchText()).isEqualTo("Apple iPhone 16 Pro 256GB");
        assertThat(query.excludeKeywords()).containsExactly("cu");
    }

    @Test
    void shouldFallBackToTheRawNameWhenTheModelFails() {
        var client = mock(LlmClient.class);
        when(client.entity(anyString(), anyString(), eq(LlmQuery.class))).thenThrow(new IllegalStateException("down"));

        var query = new LlmQueryNormalizer(client).normalize("  Sony WH-1000XM5 ");

        assertThat(query.rawName()).isEqualTo("Sony WH-1000XM5");
        assertThat(query.searchText()).isEqualTo("Sony WH-1000XM5");
    }

    @Test
    void shouldRejectBlankNames() {
        assertThatThrownBy(() -> new LlmQueryNormalizer(mock(LlmClient.class)).normalize(" "))
                .isInstanceOf(IllegalArgumentException.class);
    }
}
