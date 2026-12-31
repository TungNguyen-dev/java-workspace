package tungnn.tutor.java.foundation.cli;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.assertj.core.api.Assertions.entry;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.foundation.cli.ParsedArgs.OptionValue;

class ArgsUtilsTest {

    private static final ArgsSpec SPEC = ArgsSpec.builder()
            .flag("verbose", "translate")
            .value("out", "to", "tag", "sources", "llm")
            .requires("translate", "to")
            .build();

    @Test
    void parsesFlagsValuesAndPositionalsInOrder() {
        var parsed = parse("a", "--out", "dir", "--verbose", "b", "--tag=x");

        assertThat(parsed.positionals()).containsExactly("a", "b");
        assertThat(parsed.flag("verbose")).isTrue();
        assertThat(parsed.flag("translate")).isFalse();
        assertThat(parsed.has("out")).isTrue();
        assertThat(parsed.has("to")).isFalse();
        assertThat(parsed.value("out")).isEqualTo("dir");
        assertThat(parsed.options())
                .containsExactly(
                        new OptionValue("out", "dir"), new OptionValue("verbose", null), new OptionValue("tag", "x"));
    }

    @Test
    void treatsASingleDashAsAPositional() {
        assertThat(parse("-").positionals()).containsExactly("-");
    }

    @Test
    void treatsEverythingAfterTheSeparatorAsPositional() {
        var parsed = parse("--verbose", "--", "--out", "-x", "--");

        assertThat(parsed.positionals()).containsExactly("--out", "-x", "--");
        assertThat(parsed.has("out")).isFalse();
    }

    @Test
    void rejectsUnknownOptionsWithoutPrintingTheValue() {
        assertFailure("Unknown option: --pasword", "--pasword=secret");
        assertFailure("Unknown option: --nope", "--nope", "value");
        assertFailure("Unknown option: -v", "-v");
        assertFailure("Unknown option: -h", "-h");
    }

    @Test
    void acceptsAnInlineValue() {
        assertThat(parse("--out=a=b").value("out")).isEqualTo("a=b");
        assertThat(parse("--out=").value("out")).isEmpty();
        assertThat(parse("--out=--verbose").value("out")).isEqualTo("--verbose");
    }

    @Test
    void rejectsAValueOnAFlag() {
        assertFailure("Option --verbose does not take a value", "--verbose=true");
    }

    @Test
    void reportsAMissingValue() {
        assertFailure("Missing value for --out", "--out");
        assertFailure("Missing value for --out", "--out", "--verbose");
        assertFailure("Missing value for --out", "--out", "--to=vi");
        assertFailure("Missing value for --out", "--out", "--", "x");
    }

    @Test
    void takesAnUndeclaredDashTokenAsAValue() {
        assertThat(parse("--out", "-5").value("out")).isEqualTo("-5");
        assertThat(parse("--out", "--nope").value("out")).isEqualTo("--nope");
    }

    @Test
    void keepsEveryValueOfARepeatedOption() {
        var parsed = parse("--tag", "a", "--tag", "b");

        assertThat(parsed.value("tag")).isEqualTo("b");
        assertThat(parsed.values("tag")).containsExactly("a", "b");
    }

    @Test
    void givesTheFallbackForAnAbsentOption() {
        var parsed = parse();

        assertThat(parsed.value("out")).isNull();
        assertThat(parsed.value("out", "target")).isEqualTo("target");
        assertThat(parsed.values("tag")).isEmpty();
        assertThat(parsed.list("sources")).isEqualTo(List.of());
        assertThat(parsed.map("llm")).isEqualTo(Map.of());
    }

    @Test
    void splitsAList() {
        assertThat(parse("--sources", " a, b ,,c ").list("sources")).containsExactly("a", "b", "c");
    }

    @Test
    void readsAMap() {
        assertThat(parse("--llm", "provider=claude,model=x=y").map("llm"))
                .containsExactly(entry("provider", "claude"), entry("model", "x=y"));
    }

    @Test
    void rejectsABrokenMap() {
        for (var value : List.of("provider", "a=1,b", "=x", "a=1,")) {
            assertThatThrownBy(() -> parse("--llm", value).map("llm"))
                    .isInstanceOf(IllegalArgumentException.class)
                    .hasMessage("Invalid value for --llm: expected key=value[,key=value]");
        }
        assertThatThrownBy(() -> parse("--llm", "a=1,a=2").map("llm"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage("Duplicate key 'a' in --llm");
    }

    @Test
    void rejectsPositionalsWhenNoneAreAllowed() {
        var spec = ArgsSpec.builder().noPositionals().build();

        assertFailure(spec, "Unexpected argument: x", "x");
        assertFailure(spec, "Unexpected argument: x", "--", "x");
    }

    @Test
    void neverEchoesAPositionalOfASecretSpec() {
        var message = "Unexpected argument: every value must follow an option";
        var noPositionals =
                ArgsSpec.builder().value("password").noPositionals().secret().build();
        var positionalsFirst =
                ArgsSpec.builder().value("password").positionalsFirst().secret().build();

        assertFailure(noPositionals, message, "--password", "my", "secret");
        assertFailure(positionalsFirst, message, "--password", "my", "secret");
    }

    @Test
    void rejectsAPositionalAfterAnOptionWhenPositionalsComeFirst() {
        var spec = ArgsSpec.builder().flag("v").positionalsFirst().build();

        assertThat(ArgsUtils.parse(new String[] {"a", "b", "--v"}, spec).positionals())
                .containsExactly("a", "b");
        assertFailure(spec, "Unexpected argument: b", "a", "--v", "b");
    }

    @Test
    void acceptsDynamicValueOptions() {
        var spec = ArgsSpec.builder()
                .flag("v")
                .dynamicValues(name -> name.startsWith("step-"))
                .build();

        var parsed = ArgsUtils.parse(new String[] {"--step-model", "x", "--step-effort=low"}, spec);

        assertThat(parsed.value("step-model")).isEqualTo("x");
        assertThat(parsed.options())
                .containsExactly(new OptionValue("step-model", "x"), new OptionValue("step-effort", "low"));
        assertFailure(spec, "Missing value for --step-model", "--step-model", "--step-effort", "low");
        assertFailure(spec, "Unknown option: --other", "--other", "x");
    }

    @Test
    void checksRequirementsInAnyOrder() {
        assertFailure("Option --to needs --translate", "--to", "vi");
        assertThat(parse("--to", "vi", "--translate").value("to")).isEqualTo("vi");
        assertThat(parse("--translate", "--to", "vi").value("to")).isEqualTo("vi");
    }

    @Test
    void parsesEachCommandWithItsOwnOptions() {
        var spec = ArgsSpec.ofCommands(Map.of(
                "add", ArgsSpec.builder().value("due").build(),
                "list", ArgsSpec.builder().flag("overdue").noPositionals().build()));

        var add = ArgsUtils.parse(new String[] {"add", "task", "--due", "today"}, spec);
        var list = ArgsUtils.parse(new String[] {"list", "--overdue"}, spec);

        assertThat(add.command()).isEqualTo("add");
        assertThat(add.positionals()).containsExactly("task");
        assertThat(add.value("due")).isEqualTo("today");
        assertThat(list.command()).isEqualTo("list");
        assertThat(list.flag("overdue")).isTrue();
        assertThatThrownBy(() -> list.value("due")).isInstanceOf(IllegalStateException.class);
        assertFailure(spec, "Unknown option: --overdue", "add", "--overdue");
        assertFailure(spec, "Missing command");
        assertFailure(spec, "Unknown command: x", "x");
        assertFailure(spec, "Unknown command: --due", "--due=secret");
    }

    @Test
    void rejectsAskingForAnUndeclaredName() {
        var parsed = parse();

        assertThatThrownBy(() -> parsed.flag("nope")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> parsed.has("nope")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> parsed.value("nope")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> parsed.values("nope")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> parsed.list("nope")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> parsed.map("nope")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> parsed.flag("out")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> parsed.value("verbose")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(parsed::command).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void rejectsABrokenSpec() {
        assertThatThrownBy(() -> ArgsSpec.builder().flag("a").value("a")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ArgsSpec.builder().flag("a", "a")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ArgsSpec.builder().flag("--a")).isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ArgsSpec.builder().flag("a").requires("a", "b").build())
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ArgsSpec.builder().flag("b").requires("a", "b").build())
                .isInstanceOf(IllegalStateException.class);
        assertThatThrownBy(() -> ArgsSpec.ofCommands(Map.of())).isInstanceOf(IllegalStateException.class);
    }

    @Test
    void recognizesOnlyALoneHelpArgument() {
        assertThat(ArgsUtils.isHelp(new String[] {"--help"})).isTrue();
        assertThat(ArgsUtils.isHelp(new String[] {"-h"})).isTrue();
        assertThat(ArgsUtils.isHelp(new String[] {})).isFalse();
        assertThat(ArgsUtils.isHelp(new String[] {"--help", "x"})).isFalse();
    }

    private static ParsedArgs parse(String... args) {
        return ArgsUtils.parse(args, SPEC);
    }

    private static void assertFailure(String message, String... args) {
        assertFailure(SPEC, message, args);
    }

    private static void assertFailure(ArgsSpec spec, String message, String... args) {
        assertThatThrownBy(() -> ArgsUtils.parse(args, spec))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessage(message);
    }
}
