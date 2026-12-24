package tungnn.tutor.java.foundation.reflection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.lang.reflect.Field;
import org.junit.jupiter.api.Test;

class ReflectionUtilsTest {

    record Point(int x, String label) {}

    static class Pojo {
        String name;
        int age;

        Pojo() {}

        Pojo(String name, int age) {
            this.name = name;
            this.age = age;
        }
    }

    static class Ambiguous {
        Ambiguous(Integer first, Object second) {}

        Ambiguous(Object first, Integer second) {}
    }

    static class Overloaded {
        final String used;

        Overloaded(Object value) {
            used = "object";
        }

        Overloaded(String value) {
            used = "string";
        }
    }

    static class BoxedOverloads {
        final String used;

        BoxedOverloads(int value) {
            used = "int";
        }

        BoxedOverloads(Integer value) {
            used = "integer";
        }
    }

    static class PrimitiveVersusObject {
        final String used;

        PrimitiveVersusObject(int value) {
            used = "int";
        }

        PrimitiveVersusObject(Object value) {
            used = "object";
        }
    }

    static class Widening {
        final long value;

        Widening(long value) {
            this.value = value;
        }
    }

    static class Failing {
        Failing() {
            throw new IllegalStateException("boom");
        }
    }

    static class Parent {
        String parentField;
    }

    static class Child extends Parent {
        String childField;
    }

    class Inner {
        String value;
    }

    @Test
    void instantiatesRecordThroughCanonicalConstructor() {
        assertThat(ReflectionUtils.instantiate(Point.class, 3, "a")).isEqualTo(new Point(3, "a"));
    }

    @Test
    void instantiatesPojoThroughNoArgConstructor() {
        var pojo = ReflectionUtils.instantiate(Pojo.class);

        assertThat(pojo.name).isNull();
    }

    @Test
    void instantiatesPojoThroughMatchingConstructorAndBoxesPrimitives() {
        var pojo = ReflectionUtils.instantiate(Pojo.class, "bob", 7);

        assertThat(pojo.name).isEqualTo("bob");
        assertThat(pojo.age).isEqualTo(7);
    }

    @Test
    void rejectsAmbiguousConstructors() {
        assertThatThrownBy(() -> ReflectionUtils.instantiate(Ambiguous.class, 1, 2))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ambiguous");
    }

    @Test
    void choosesMostSpecificConstructor() {
        assertThat(ReflectionUtils.instantiate(Overloaded.class, "x").used).isEqualTo("string");
        assertThat(ReflectionUtils.instantiate(Overloaded.class, 1).used).isEqualTo("object");
    }

    @Test
    void prefersCandidatesThatNeedNoUnboxing() {
        assertThat(ReflectionUtils.instantiate(BoxedOverloads.class, 1).used).isEqualTo("integer");
        assertThat(ReflectionUtils.instantiate(PrimitiveVersusObject.class, 1).used)
                .isEqualTo("object");
    }

    @Test
    void widensPrimitiveArguments() {
        assertThat(ReflectionUtils.instantiate(Widening.class, 5).value).isEqualTo(5L);
    }

    @Test
    void reportsMissingConstructorAsIllegalArgument() {
        assertThatThrownBy(() -> ReflectionUtils.instantiate(Widening.class, "x"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("No constructor");
    }

    @Test
    void unwrapsConstructorFailure() {
        assertThatThrownBy(() -> ReflectionUtils.instantiate(Failing.class))
                .isInstanceOf(IllegalStateException.class)
                .hasCauseInstanceOf(IllegalStateException.class)
                .hasRootCauseMessage("boom");
    }

    @Test
    void canonicalConstructorIsOnlyDefinedForRecords() {
        assertThatThrownBy(() -> ReflectionUtils.findCanonicalConstructor(Pojo.class))
                .isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void instanceFieldsIncludeInheritedAndSkipSynthetic() {
        assertThat(ReflectionUtils.instanceFields(Child.class, ReflectionScope.HIERARCHY))
                .extracting(Field::getName)
                .containsExactly("parentField", "childField");
        assertThat(ReflectionUtils.instanceFields(Inner.class, ReflectionScope.HIERARCHY))
                .extracting(Field::getName)
                .containsExactly("value");
    }
}
