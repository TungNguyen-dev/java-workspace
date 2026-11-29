package tungnn.tutor.java.core.lib.reflection;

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
        Ambiguous(String value) {}

        Ambiguous(Object value) {}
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
        assertThatThrownBy(() -> ReflectionUtils.instantiate(Ambiguous.class, "x"))
                .isInstanceOf(IllegalArgumentException.class)
                .hasMessageContaining("Ambiguous");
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
        assertThat(ReflectionUtils.instanceFields(Child.class, MemberScope.HIERARCHY))
                .extracting(Field::getName)
                .containsExactly("parentField", "childField");
        assertThat(ReflectionUtils.instanceFields(Inner.class, MemberScope.HIERARCHY))
                .extracting(Field::getName)
                .containsExactly("value");
    }
}
