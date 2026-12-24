package tungnn.tutor.java.foundation.reflection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class BeanPropertyParserUtilsTest {

    record Point(int x, String label) {}

    static class Base {
        private String id;

        public String getId() {
            return id;
        }

        public void setId(String id) {
            this.id = id;
        }
    }

    static class Person extends Base {
        private String name;
        private boolean active;
        private boolean isAdmin;

        public String getName() {
            return name;
        }

        public void setName(String name) {
            this.name = name;
        }

        public void setName(Object name) {
            this.name = String.valueOf(name);
        }

        public boolean isActive() {
            return active;
        }

        public void setActive(boolean active) {
            this.active = active;
        }

        public boolean isAdmin() {
            return isAdmin;
        }

        public void setAdmin(boolean admin) {
            this.isAdmin = admin;
        }
    }

    static class GetPrefixed {
        private boolean active;

        public boolean getActive() {
            return active;
        }
    }

    private static BeanPropertyParserUtils.BeanProperty property(Class<?> clazz, String name) {
        return BeanPropertyParserUtils.parse(clazz).stream()
                .filter(p -> p.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void recordPropertiesAreReadableButNotWritable() {
        var properties = BeanPropertyParserUtils.parse(Point.class);

        assertThat(properties)
                .extracting(BeanPropertyParserUtils.BeanProperty::name)
                .containsExactly("x", "label");
        assertThat(properties).allMatch(BeanPropertyParserUtils.BeanProperty::readable);
        assertThat(properties).noneMatch(BeanPropertyParserUtils.BeanProperty::writable);
    }

    @Test
    void includesInheritedProperties() {
        assertThat(BeanPropertyParserUtils.parse(Person.class))
                .extracting(BeanPropertyParserUtils.BeanProperty::name)
                .contains("id", "name", "active");
        assertThat(property(Person.class, "id").readable()).isTrue();
    }

    @Test
    void resolvesSetterAmongOverloads() {
        var setter = property(Person.class, "name").setter();

        assertThat(setter).isNotNull();
        assertThat(setter.getParameterTypes()[0]).isEqualTo(String.class);
    }

    @Test
    void resolvesBooleanAccessorsByIsPrefix() {
        var active = property(Person.class, "active");

        assertThat(active.getter().getName()).isEqualTo("isActive");
        assertThat(active.setter().getName()).isEqualTo("setActive");
    }

    @Test
    void resolvesBooleanFieldNamedWithIsPrefix() {
        var admin = property(Person.class, "isAdmin");

        assertThat(admin.getter().getName()).isEqualTo("isAdmin");
        assertThat(admin.setter().getName()).isEqualTo("setAdmin");
    }

    @Test
    void resolvesBooleanAccessorByGetPrefix() {
        assertThat(property(GetPrefixed.class, "active").getter().getName()).isEqualTo("getActive");
    }

    @Test
    void rejectsNullClass() {
        assertThatThrownBy(() -> BeanPropertyParserUtils.parse(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("clazz must not be null");
    }

    @Test
    void scopesPropertiesByDeclaringClass() {
        assertThat(BeanPropertyParserUtils.parse(Person.class, BeanPropertyScope.DECLARED))
                .extracting(BeanPropertyParserUtils.BeanProperty::name)
                .containsExactlyInAnyOrder("name", "active", "isAdmin");
        assertThat(BeanPropertyParserUtils.parse(Person.class, BeanPropertyScope.INHERITED))
                .extracting(BeanPropertyParserUtils.BeanProperty::name)
                .containsExactly("id");
        assertThat(BeanPropertyParserUtils.parse(Person.class, BeanPropertyScope.ALL))
                .extracting(BeanPropertyParserUtils.BeanProperty::name)
                .containsExactlyInAnyOrder("id", "name", "active", "isAdmin");
    }

    @Test
    void recordHasNoInheritedProperties() {
        assertThat(BeanPropertyParserUtils.parse(Point.class, BeanPropertyScope.INHERITED))
                .isEmpty();
        assertThat(BeanPropertyParserUtils.parse(Point.class, BeanPropertyScope.DECLARED))
                .hasSize(2);
    }

    interface Named {
        String name();

        default String getTitle() {
            return name();
        }
    }

    static class Titled implements Named {
        private String title;

        @Override
        public String name() {
            return "n";
        }
    }

    static class LooseSetter {
        private String name;

        public void setName(Object name) {
            this.name = String.valueOf(name);
        }
    }

    @Test
    void resolvesGetterFromInterfaceDefaultMethod() {
        assertThat(property(Titled.class, "title").getter().getName()).isEqualTo("getTitle");
    }

    static class Counter {
        private int age;
        private String label;

        public void setAge(Integer age) {
            this.age = age;
        }

        public void setLabel(Object label) {
            this.label = String.valueOf(label);
        }

        public void setLabel(CharSequence label) {
            this.label = label.toString();
        }
    }

    @Test
    void bindsSetterAcceptingSupertypeOrBoxedTypeOfField() {
        assertThat(property(Counter.class, "age").setter()).isNotNull();
        assertThat(property(LooseSetter.class, "name").setter().getParameterTypes()[0])
                .isEqualTo(Object.class);
    }

    @Test
    void picksMostSpecificAcceptingSetter() {
        assertThat(property(Counter.class, "label").setter().getParameterTypes()[0])
                .isEqualTo(CharSequence.class);
    }

    static class HidingParent {
        String code;
        String extra;
    }

    static class HidingChild extends HidingParent {
        int code;
    }

    @Test
    void hiddenSuperclassFieldDoesNotCreateDuplicateProperty() {
        var properties = BeanPropertyParserUtils.parse(HidingChild.class, BeanPropertyScope.ALL);

        assertThat(properties)
                .extracting(BeanPropertyParserUtils.BeanProperty::name)
                .containsExactlyInAnyOrder("code", "extra");
        assertThat(property(HidingChild.class, "code").type()).isEqualTo(int.class);
        assertThat(BeanPropertyParserUtils.parse(HidingChild.class, BeanPropertyScope.INHERITED))
                .extracting(BeanPropertyParserUtils.BeanProperty::name)
                .containsExactly("extra");
    }

    @Test
    void cachesPropertiesPerClassAndScope() {
        assertThat(BeanPropertyParserUtils.parse(Person.class))
                .isSameAs(BeanPropertyParserUtils.parse(Person.class, BeanPropertyScope.ALL));
    }

    @Test
    void declaredScopeIgnoresInterfaceDefaultMethods() {
        assertThat(BeanPropertyParserUtils.parse(Titled.class, BeanPropertyScope.DECLARED))
                .extracting(BeanPropertyParserUtils.BeanProperty::name)
                .containsExactly("title");
    }

    @Test
    void inheritedPropertiesIncludePrivateSuperclassFieldsUnlikeInheritedFields() {
        assertThat(ReflectionUtils.fields(Person.class, ReflectionScope.INHERITED))
                .extracting(java.lang.reflect.Field::getName)
                .doesNotContain("id");
        assertThat(BeanPropertyParserUtils.parse(Person.class, BeanPropertyScope.INHERITED))
                .extracting(BeanPropertyParserUtils.BeanProperty::name)
                .containsExactly("id");
    }

    static class WrapperBean {
        private Integer age;
        private int count;

        public void setAge(int age) {
            this.age = age;
        }

        public void setCount(Integer count) {
            this.count = count;
        }
    }

    @Test
    void doesNotBindPrimitiveSetterToWrapperField() {
        assertThat(property(WrapperBean.class, "age").writable()).isFalse();
        assertThat(property(WrapperBean.class, "count").writable()).isTrue();
    }
}
