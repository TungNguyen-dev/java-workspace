package tungnn.tutor.java.tool.hub.app.ui;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.tool.hub.api.ParamSpec;
import tungnn.tutor.java.tool.hub.api.ToolDescriptor;
import tungnn.tutor.java.tool.hub.api.ToolLayout;

class ToolViewTest {
    private static ToolView view(List<ParamSpec> params) {
        return new ToolView(
                new ToolDescriptor("t", "T", "d", "c", ToolLayout.FORM), ToolLayout.FORM, FieldViewFactory.of(params));
    }

    @Test
    void fieldsKeepTheirVisibilityCondition() {
        ToolView v = view(List.of(new ParamSpec("a", "string", false, "A").withVisibleWhen("source=x")));

        assertEquals("source=x", v.fields().getFirst().visibleWhen());
    }

    @Test
    void onlyTheFilesTypeAcceptsSeveralFiles() {
        ToolView v = view(List.of(new ParamSpec("a", "file", false, "A"), new ParamSpec("b", "files", false, "B")));

        assertEquals(Widget.FILE, v.fields().get(1).widget());
        assertFalse(v.fields().get(0).multiple());
        assertTrue(v.fields().get(1).multiple());
    }

    @Test
    void folderTypeIsAMultiFileDirectoryPicker() {
        ToolView v = view(List.of(new ParamSpec("d", "folder", false, "D"), new ParamSpec("b", "files", false, "B")));

        assertEquals(Widget.FILE, v.fields().get(0).widget());
        assertTrue(v.fields().get(0).multiple());
        assertTrue(v.fields().get(0).directory());
        assertFalse(v.fields().get(1).directory());
    }

    @Test
    void groupsKeepOrderAndMergeNamedGroups() {
        ToolView v = view(List.of(
                new ParamSpec("a", "string", false, "A"),
                new ParamSpec("s1", "boolean", false, "S1", null, null, "Steps"),
                new ParamSpec("b", "string", false, "B"),
                new ParamSpec("s2", "boolean", false, "S2", null, null, "Steps"),
                new ParamSpec("x", "string", false, "X", null, null, ParamSpec.ADVANCED)));

        List<FieldGroup> groups = v.groupsOf(v.fields());

        assertEquals(4, groups.size());
        assertNull(groups.get(0).name());
        assertEquals("Steps", groups.get(1).name());
        assertEquals(2, groups.get(1).fields().size());
        assertTrue(groups.get(1).allCheckboxes());
        assertFalse(groups.get(1).collapsible());
        assertNull(groups.get(2).name());
        assertTrue(groups.get(3).collapsible());
    }

    @Test
    void advancedGroupStaysLastEvenWhenItsFieldComesFirst() {
        ToolView v = view(List.of(
                new ParamSpec("x", "string", false, "X", null, null, ParamSpec.ADVANCED),
                new ParamSpec("a", "string", false, "A"),
                new ParamSpec("s1", "boolean", false, "S1", null, null, "Steps")));

        List<FieldGroup> groups = v.groupsOf(v.fields());

        assertEquals(3, groups.size());
        assertNull(groups.get(0).name());
        assertEquals("Steps", groups.get(1).name());
        assertEquals(ParamSpec.ADVANCED, groups.get(2).name());
    }

    @Test
    void advancedGroupOpensOnlyWhenAFieldHasAnError() {
        ToolView v = view(List.of(new ParamSpec("x", "string", false, "X", null, null, ParamSpec.ADVANCED)));
        FieldGroup g = v.groupsOf(v.fields()).get(0);

        assertFalse(g.hasError(Map.of()));
        assertFalse(g.hasError(Map.of("other", "bad")));
        assertTrue(g.hasError(Map.of("x", "bad")));
    }
}
