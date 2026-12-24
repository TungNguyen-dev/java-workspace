package tungnn.tutor.java.tool.hub.api;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class ToolValueTypesTest {

    @Test
    void shouldBuildSuccessfulIncompleteAndFailedResults() {
        assertThat(ToolResult.ok("data")).isEqualTo(new ToolResult(true, "data", null, false));
        assertThat(ToolResult.incomplete("data", "partial")).isEqualTo(new ToolResult(true, "data", "partial", true));
        assertThat(ToolResult.fail("boom")).isEqualTo(new ToolResult(false, null, "boom", false));
    }

    @Test
    void shouldFillTheDefaultsOfAnEmptyFile() {
        var file = new ToolFile(" ", null, null);

        assertThat(file.filename()).isEqualTo("file");
        assertThat(file.contentType()).isEqualTo("application/octet-stream");
        assertThat(file.size()).isZero();
    }

    @Test
    void shouldDefaultTheLayoutToAuto() {
        assertThat(new ToolDescriptor("id", "name", "description", "category").layout())
                .isEqualTo(ToolLayout.AUTO);
        assertThat(new ToolDescriptor("id", "name", "description", "category", null).layout())
                .isEqualTo(ToolLayout.AUTO);
    }

    @Test
    void shouldLeaveTheOptionalPartsOfAShortParamSpecEmpty() {
        assertThat(new ParamSpec("text", "text", true, "Content"))
                .isEqualTo(new ParamSpec("text", "text", true, "Content", null, null, null));
    }
}
