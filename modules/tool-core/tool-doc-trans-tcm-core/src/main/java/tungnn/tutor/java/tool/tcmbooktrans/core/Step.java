package tungnn.tutor.java.tool.tcmbooktrans.core;

import java.util.Arrays;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.stream.Collectors;

public enum Step {
    INGEST_DOCUMENT("ingest-document", Stage.INTAKE, "ingest-document", false),
    READ_SOURCE("read-source", Stage.INTAKE, "read-source", false),
    CORRECT_TEXT("correct-text", Stage.PREPROCESS, "text-correct", true),
    SCAN_SOURCE("scan-source", Stage.PREPROCESS, "scan-source", false),
    REBUILD_STRUCTURE("rebuild-structure", Stage.PREPROCESS, "structure-source", true),
    LOAD_GLOSSARY("load-glossary", Stage.PREPROCESS, "glossary", false),
    TRANSLATE("translate", Stage.TRANSLATE, "translate", true),
    LOCALIZE_HEADINGS("localize-headings", Stage.TRANSLATE, "localize-headings", false),
    REFINE_TRANSLATION("refine-translation", Stage.TRANSLATE, "polish-target", true),
    FORMAT_FORMULAS("format-formulas", Stage.TRANSLATE, "format-target", true),
    SCAN_TRANSLATION("scan-translation", Stage.QA, "scan-target", false),
    VERIFY_DOSES("verify-doses", Stage.QA, "verify-doses", false),
    EXPORT_DOCX("export-docx", Stage.PUBLISH, "export", true);

    private final String cliName;
    private final Stage stage;
    private final String cacheNamespace;
    private final boolean selectable;

    Step(String cliName, Stage stage, String cacheNamespace, boolean selectable) {
        this.cliName = cliName;
        this.stage = stage;
        this.cacheNamespace = cacheNamespace;
        this.selectable = selectable;
    }

    public static Step byCliName(String name) {
        var normalized = name == null ? "" : name.strip().toLowerCase(Locale.ROOT);
        return Arrays.stream(values())
                .filter(step -> step.selectable && step.cliName.equals(normalized))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException(
                        "Unknown step '" + normalized + "'. Valid steps: " + validNames()));
    }

    public static Set<Step> all() {
        return selectableSteps();
    }

    public static String validNames() {
        return Arrays.stream(values())
                .filter(Step::selectable)
                .map(Step::cliName)
                .collect(Collectors.joining(", "));
    }

    public static Set<Step> parse(String csv) {
        var steps = EnumSet.noneOf(Step.class);
        if (csv != null) {
            for (var part : csv.split(",")) {
                var name = part.strip().toLowerCase(Locale.ROOT);
                if (name.isEmpty()) {
                    continue;
                }
                steps.add(byCliName(name));
            }
        }
        if (steps.isEmpty()) {
            throw new IllegalArgumentException("No steps given. Valid steps: " + validNames());
        }
        return steps;
    }

    private static Set<Step> selectableSteps() {
        var steps = EnumSet.noneOf(Step.class);
        for (var step : values()) {
            if (step.selectable) {
                steps.add(step);
            }
        }
        return steps;
    }

    public String cliName() {
        return cliName;
    }

    public Stage stage() {
        return stage;
    }

    public String cacheNamespace() {
        // The name the step had before it was renamed: the cache keys of LLM answers contain it,
        // and changing it would make every earlier answer miss and be paid for again
        return cacheNamespace;
    }

    public boolean selectable() {
        return selectable;
    }

    public boolean usesLlm() {
        return this == CORRECT_TEXT
                || this == TRANSLATE
                || this == REFINE_TRANSLATION
                || this == FORMAT_FORMULAS;
    }

    public boolean bestEffort() {
        return this == REFINE_TRANSLATION || this == FORMAT_FORMULAS;
    }

    public String envName() {
        return name();
    }

    public String filePrefix() {
        return "%02d_".formatted(ordinal());
    }

    public String outputName(String extension) {
        return filePrefix() + cliName.replace('-', '_') + "." + extension;
    }
}
