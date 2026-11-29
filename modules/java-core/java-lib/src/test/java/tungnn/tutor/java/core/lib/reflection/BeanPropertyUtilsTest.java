package tungnn.tutor.java.core.lib.reflection;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;

class BeanPropertyUtilsTest {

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

    private static BeanPropertyUtils.BeanProperty property(Class<?> clazz, String name) {
        return BeanPropertyUtils.propertiesOf(clazz).stream()
                .filter(p -> p.name().equals(name))
                .findFirst()
                .orElseThrow();
    }

    @Test
    void recordPropertiesAreReadableButNotWritable() {
        var properties = BeanPropertyUtils.propertiesOf(Point.class);

        assertThat(properties).extracting(BeanPropertyUtils.BeanProperty::name).containsExactly("x", "label");
        assertThat(properties).allMatch(BeanPropertyUtils.BeanProperty::readable);
        assertThat(properties).noneMatch(BeanPropertyUtils.BeanProperty::writable);
    }

    @Test
    void includesInheritedProperties() {
        assertThat(BeanPropertyUtils.propertiesOf(Person.class))
                .extracting(BeanPropertyUtils.BeanProperty::name)
                .contains("id", "name", "active");
        assertThat(property(Person.class, "id").readable()).isTrue();
    }

    @Test
    void resolvesSetterAmongOverloads() {
        var setter = property(Person.class, "name").setter();

        assertThat(setter).isNotNull();
        assertThat(setter.getParameterTypes()[0]).isIn(String.class, Object.class);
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
        assertThatThrownBy(() -> BeanPropertyUtils.propertiesOf(null))
                .isInstanceOf(NullPointerException.class)
                .hasMessage("clazz must not be null");
    }

    @Test
    void scopesPropertiesByDeclaringClass() {
        assertThat(BeanPropertyUtils.propertiesOf(Person.class, MemberScope.DECLARED))
                .extracting(BeanPropertyUtils.BeanProperty::name)
                .containsExactlyInAnyOrder("name", "active", "isAdmin");
        assertThat(BeanPropertyUtils.propertiesOf(Person.class, MemberScope.INHERITED))
                .extracting(BeanPropertyUtils.BeanProperty::name)
                .containsExactly("id");
        assertThat(BeanPropertyUtils.propertiesOf(Person.class, MemberScope.ALL))
                .extracting(BeanPropertyUtils.BeanProperty::name)
                .containsExactlyInAnyOrder("id", "name", "active", "isAdmin");
    }

    @Test
    void recordHasNoInheritedProperties() {
        assertThat(BeanPropertyUtils.propertiesOf(Point.class, MemberScope.INHERITED))
                .isEmpty();
        assertThat(BeanPropertyUtils.propertiesOf(Point.class, MemberScope.DECLARED))
                .hasSize(2);
    }
}
