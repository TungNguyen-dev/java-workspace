package tungnn.tutor.java.core.lib.reflection;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.core.lib.reflection.fixture.Marker;
import tungnn.tutor.java.core.lib.reflection.fixture.Named;
import tungnn.tutor.java.core.lib.reflection.fixture.OtherPackageBase;

class MemberScopeTest {

    static class Sub extends OtherPackageBase implements Named {

        public static final int LIMIT = 10;

        public String publicField;

        @Marker
        private String own;

        @Override
        public String overridden() {
            return "sub";
        }

        @Marker
        public String subMethod() {
            return "sub";
        }
    }

    private static java.util.List<String> fieldNames(MemberScope scope) {
        return ReflectionUtils.fields(Sub.class, scope).stream().map(Field::getName).toList();
    }

    private static java.util.List<String> methodNames(MemberScope scope) {
        return ReflectionUtils.methods(Sub.class, scope).stream().map(Method::getName).toList();
    }

    @Test
    void declaredFieldsOnlyContainOwnMembers() {
        assertThat(fieldNames(MemberScope.DECLARED)).containsExactlyInAnyOrder("LIMIT", "publicField", "own");
    }

    @Test
    void inheritedFieldsFollowJavaRules() {
        assertThat(fieldNames(MemberScope.INHERITED))
                .contains("protectedField", "BASE_CONSTANT", "PREFIX")
                .doesNotContain("privateField", "packageField", "publicField", "own");
    }

    @Test
    void allFieldsCombineDeclaredAndInherited() {
        assertThat(fieldNames(MemberScope.ALL))
                .containsAll(fieldNames(MemberScope.DECLARED))
                .containsAll(fieldNames(MemberScope.INHERITED));
    }

    @Test
    void hierarchyFieldsIncludePrivateSuperclassMembersButNotInterfaces() {
        assertThat(fieldNames(MemberScope.HIERARCHY))
                .contains("privateField", "packageField", "own")
                .doesNotContain("PREFIX");
    }

    @Test
    void inheritedMethodsFollowJavaRules() {
        assertThat(methodNames(MemberScope.INHERITED))
                .contains("baseName", "baseStatic", "displayName", "toString")
                .doesNotContain("packageMethod", "of");
        assertThat(ReflectionUtils.findMethod(Sub.class, "overridden", MemberScope.INHERITED))
                .isEmpty();
        assertThat(ReflectionUtils.findMethod(Sub.class, "overridden", MemberScope.ALL))
                .get()
                .extracting(Method::getDeclaringClass)
                .isEqualTo(Sub.class);
    }

    @Test
    void hierarchyMethodsKeepOverridingDeclarationOnly() {
        var overridden = ReflectionUtils.methods(Sub.class, MemberScope.HIERARCHY).stream()
                .filter(method -> method.getName().equals("overridden"))
                .toList();

        assertThat(overridden).singleElement().extracting(Method::getDeclaringClass).isEqualTo(Sub.class);
        assertThat(methodNames(MemberScope.HIERARCHY)).contains("packageMethod").doesNotContain("displayName");
    }

    @Test
    void staticFieldsAndConstants() {
        assertThat(ReflectionUtils.staticFields(Sub.class, MemberScope.ALL))
                .extracting(Field::getName)
                .contains("LIMIT", "BASE_CONSTANT", "PREFIX");
        assertThat(ReflectionUtils.constants(Sub.class, MemberScope.DECLARED))
                .extracting(Field::getName)
                .containsExactly("LIMIT");
        assertThat(ReflectionUtils.instanceFields(Sub.class, MemberScope.DECLARED))
                .extracting(Field::getName)
                .containsExactlyInAnyOrder("publicField", "own");
    }

    @Test
    void staticAndInstanceMethodsAreSeparated() {
        assertThat(ReflectionUtils.staticMethods(Sub.class, MemberScope.ALL))
                .extracting(Method::getName)
                .contains("baseStatic")
                .doesNotContain("of");
        assertThat(ReflectionUtils.instanceMethods(Sub.class, MemberScope.DECLARED))
                .extracting(Method::getName)
                .contains("overridden", "subMethod")
                .doesNotContain("baseStatic");
    }

    @Test
    void findFieldReturnsNearestDeclaration() {
        assertThat(ReflectionUtils.findField(Sub.class, "publicField", MemberScope.ALL))
                .get()
                .extracting(Field::getDeclaringClass)
                .isEqualTo(Sub.class);
        assertThat(ReflectionUtils.findField(Sub.class, "publicField", MemberScope.HIERARCHY))
                .get()
                .extracting(Field::getDeclaringClass)
                .isEqualTo(Sub.class);
        assertThat(ReflectionUtils.findField(Sub.class, "missing", MemberScope.ALL))
                .isEmpty();
    }

    @Test
    void findMethodMatchesParameterTypes() {
        assertThat(ReflectionUtils.findMethod(Sub.class, "subMethod", MemberScope.DECLARED))
                .isPresent();
        assertThat(ReflectionUtils.findMethod(Sub.class, "subMethod", MemberScope.DECLARED, String.class))
                .isEmpty();
    }

    @Test
    void findsAnnotatedMembers() {
        assertThat(ReflectionUtils.fieldsAnnotatedWith(Sub.class, Marker.class, MemberScope.ALL))
                .extracting(Field::getName)
                .containsExactlyInAnyOrder("own", "protectedField");
        assertThat(ReflectionUtils.methodsAnnotatedWith(Sub.class, Marker.class, MemberScope.ALL))
                .extracting(Method::getName)
                .containsExactly("subMethod");
    }

    @Test
    void listsSuperclassesAndInterfaces() {
        assertThat(ReflectionUtils.superclasses(Sub.class)).containsExactly(OtherPackageBase.class, Object.class);
        assertThat(ReflectionUtils.interfaces(Sub.class)).containsExactly(Named.class);
        assertThat(ReflectionUtils.superclasses(Object.class)).isEmpty();
    }
}
