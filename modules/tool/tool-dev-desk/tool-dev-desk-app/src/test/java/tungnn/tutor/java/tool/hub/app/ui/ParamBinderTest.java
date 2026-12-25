package tungnn.tutor.java.tool.hub.app.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.web.multipart.MultipartFile;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolFile;
import tungnn.tutor.java.tool.hub.core.view.FieldView;
import tungnn.tutor.java.tool.hub.core.view.FieldViewFactory;

class ParamBinderTest {

    private static final List<FieldView> FIELDS = FieldViewFactory.of(List.of(
            new ParamSpec("preset", "string", false, "Preset", "value"),
            new ParamSpec("plain", "string", false, "Plain")));

    @Test
    void marksAClearedPreFilledFieldWithNull() {
        var input = ParamBinder.bind(FIELDS, Map.of("preset", "", "plain", ""), Map.of())
                .input();

        assertTrue(input.containsKey("preset"));
        assertNull(input.get("preset"));
        assertFalse(input.containsKey("plain"));
    }

    @Test
    void ignoresFieldsWhoseConditionIsNotMet() {
        var fields = FieldViewFactory.of(List.of(
                new ParamSpec("source", "enum:a|b", true, "Source", "a"),
                new ParamSpec("first", "string", true, "First").withVisibleWhen("source=a"),
                new ParamSpec("second", "number", true, "Second").withVisibleWhen("source=b")));

        var bound = ParamBinder.bind(fields, Map.of("source", "a", "first", "x", "second", "nan"), Map.of());

        assertFalse(bound.hasErrors());
        assertEquals(Map.of("source", "a", "first", "x"), bound.input());
    }

    private static final List<FieldView> UPLOADS = FieldViewFactory.of(
            List.of(new ParamSpec("one", "file", false, "One"), new ParamSpec("many", "files", true, "Many")));

    private static MultipartFile upload(String filename, String content) {
        return new MockMultipartFile("f", filename, "text/plain", content.getBytes());
    }

    @Test
    void lockedCheckboxIsAlwaysOnEvenWhenTheBrowserSendsNothing() {
        var fields = FieldViewFactory.of(List.of(
                new ParamSpec("on", "boolean", false, "On", "true").withLocked(),
                new ParamSpec("free", "boolean", false, "Free", "true")));

        var input = ParamBinder.bind(fields, Map.of(), Map.of()).input();

        assertEquals(true, input.get("on"));
        assertEquals(false, input.get("free"));
    }

    @Test
    void lockedParamBecomesALockedField() {
        var fields = FieldViewFactory.of(List.of(
                new ParamSpec("on", "boolean", false, "On", "true").withLocked(),
                new ParamSpec("free", "boolean", false, "Free", "true")));

        assertTrue(fields.get(0).locked());
        assertFalse(fields.get(1).locked());
        assertTrue(FieldViewFactory.of(
                        new ParamSpec("on", "boolean", false, "On").withLocked().withMcpHint("h"))
                .locked());
    }

    @Test
    void folderFieldKeepsTheRelativePathsOfItsFiles() {
        var fields = FieldViewFactory.of(List.of(new ParamSpec("dir", "folder", true, "Dir")));
        var parts = List.of(upload("spec/a/b.txt", "b"), upload("spec/c.txt", "c"));

        var input = ParamBinder.bind(fields, Map.of(), Map.of("dir", parts)).input();

        assertEquals(
                List.of("spec/a/b.txt", "spec/c.txt"),
                ((List<?>) input.get("dir"))
                        .stream().map(file -> ((ToolFile) file).filename()).toList());
    }

    @Test
    void bindsEveryFileOfAMultiFileField() {
        var parts = List.of(upload("a.md", "a"), upload("b.md", "b"));

        var input = ParamBinder.bind(UPLOADS, Map.of(), Map.of("one", parts, "many", parts))
                .input();

        assertEquals("a.md", ((ToolFile) input.get("one")).filename());
        assertEquals(
                List.of("a.md", "b.md"),
                ((List<?>) input.get("many"))
                        .stream().map(f -> ((ToolFile) f).filename()).toList());
    }

    @Test
    void rejectsARequiredMultiFileFieldWithoutAChosenFile() {
        var bound = ParamBinder.bind(UPLOADS, Map.of(), Map.of("many", List.of(upload("", ""))));

        assertEquals("Please choose at least one file", bound.errors().get("many"));
    }

    @Test
    void leavesOutAFieldThatWasNotSent() {
        var input = ParamBinder.bind(FIELDS, Map.of(), Map.of()).input();

        assertFalse(input.containsKey("preset"));
    }

    private static final List<FieldView> DEPENDENT = FieldViewFactory.of(List.of(
            new ParamSpec("provider", "enum:a|b", true, "Provider"),
            new ParamSpec("model", "enum:m1|m2", true, "Model")
                    .withOptionsBy("provider", Map.of("a", List.of("m1"), "b", List.of("m2")))));

    @Test
    void rejectsAnOptionTheControllerDoesNotAllow() {
        var bound = ParamBinder.bind(DEPENDENT, Map.of("provider", "a", "model", "m2"), Map.of());

        assertTrue(bound.hasErrors());
        assertTrue(bound.errors().get("model").contains("not available for provider 'a'"));
    }

    @Test
    void acceptsAnOptionTheControllerAllows() {
        var bound = ParamBinder.bind(DEPENDENT, Map.of("provider", "b", "model", "m2"), Map.of());

        assertFalse(bound.hasErrors());
        assertEquals("m2", bound.input().get("model"));
    }
}
