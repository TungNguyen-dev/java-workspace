package tungnn.tutor.java.foundation.reflection;

import static org.assertj.core.api.Assertions.assertThat;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.stream.Stream;
import org.junit.jupiter.api.Test;
import tungnn.tutor.java.foundation.reflection.fixture.Marker;
import tungnn.tutor.java.foundation.reflection.fixture.Named;
import tungnn.tutor.java.foundation.reflection.fixture.OtherPackageBase;

class ReflectionScopeTest {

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

    private static java.util.List<String> fieldNames(ReflectionScope scope) {
        return ReflectionUtils.fields(Sub.class, scope).stream()
                .map(Field::getName)
                .toList();
    }

    private static java.util.List<String> methodNames(ReflectionScope scope) {
        return ReflectionUtils.methods(Sub.class, scope).stream()
                .map(Method::getName)
                .toList();
    }

    @Test
    void declaredFieldsOnlyContainOwnMembers() {
        assertThat(fieldNames(ReflectionScope.DECLARED)).containsExactlyInAnyOrder("LIMIT", "publicField", "own");
    }

    @Test
    void inheritedFieldsFollowJavaRules() {
        assertThat(fieldNames(ReflectionScope.INHERITED))
                .contains("protectedField", "BASE_CONSTANT", "PREFIX")
                .doesNotContain("privateField", "packageField", "publicField", "own");
    }

    @Test
    void allFieldsCombineDeclaredAndInherited() {
        assertThat(fieldNames(ReflectionScope.ALL))
                .containsAll(fieldNames(ReflectionScope.DECLARED))
                .containsAll(fieldNames(ReflectionScope.INHERITED));
    }

    @Test
    void hierarchyFieldsIncludePrivateSuperclassMembersButNotInterfaces() {
        assertThat(fieldNames(ReflectionScope.HIERARCHY))
                .contains("privateField", "packageField", "own")
                .doesNotContain("PREFIX");
    }

    @Test
    void inheritedMethodsFollowJavaRules() {
        assertThat(methodNames(ReflectionScope.INHERITED))
                .contains("baseName", "baseStatic", "displayName", "toString")
                .doesNotContain("packageMethod", "of");
        assertThat(ReflectionUtils.findMethod(Sub.class, "overridden", ReflectionScope.INHERITED))
                .isEmpty();
        assertThat(ReflectionUtils.findMethod(Sub.class, "overridden", ReflectionScope.ALL))
                .get()
                .extracting(Method::getDeclaringClass)
                .isEqualTo(Sub.class);
    }

    @Test
    void hierarchyMethodsKeepOverridingDeclarationOnly() {
        var overridden = ReflectionUtils.methods(Sub.class, ReflectionScope.HIERARCHY).stream()
                .filter(method -> method.getName().equals("overridden"))
                .toList();

        assertThat(overridden)
                .singleElement()
                .extracting(Method::getDeclaringClass)
                .isEqualTo(Sub.class);
        assertThat(methodNames(ReflectionScope.HIERARCHY))
                .contains("packageMethod", "displayName")
                .doesNotContain("of");
    }

    @Test
    void staticFieldsAndConstants() {
        assertThat(ReflectionUtils.staticFields(Sub.class, ReflectionScope.ALL))
                .extracting(Field::getName)
                .contains("LIMIT", "BASE_CONSTANT", "PREFIX");
        assertThat(ReflectionUtils.constants(Sub.class, ReflectionScope.DECLARED))
                .extracting(Field::getName)
                .containsExactly("LIMIT");
        assertThat(ReflectionUtils.instanceFields(Sub.class, ReflectionScope.DECLARED))
                .extracting(Field::getName)
                .containsExactlyInAnyOrder("publicField", "own");
    }

    @Test
    void staticAndInstanceMethodsAreSeparated() {
        assertThat(ReflectionUtils.staticMethods(Sub.class, ReflectionScope.ALL))
                .extracting(Method::getName)
                .contains("baseStatic")
                .doesNotContain("of");
        assertThat(ReflectionUtils.instanceMethods(Sub.class, ReflectionScope.DECLARED))
                .extracting(Method::getName)
                .contains("overridden", "subMethod")
                .doesNotContain("baseStatic");
    }

    @Test
    void findFieldReturnsNearestDeclaration() {
        assertThat(ReflectionUtils.findField(Sub.class, "publicField", ReflectionScope.ALL))
                .get()
                .extracting(Field::getDeclaringClass)
                .isEqualTo(Sub.class);
        assertThat(ReflectionUtils.findField(Sub.class, "publicField", ReflectionScope.HIERARCHY))
                .get()
                .extracting(Field::getDeclaringClass)
                .isEqualTo(Sub.class);
        assertThat(ReflectionUtils.findField(Sub.class, "missing", ReflectionScope.ALL))
                .isEmpty();
    }

    @Test
    void findMethodMatchesParameterTypes() {
        assertThat(ReflectionUtils.findMethod(Sub.class, "subMethod", ReflectionScope.DECLARED))
                .isPresent();
        assertThat(ReflectionUtils.findMethod(Sub.class, "subMethod", ReflectionScope.DECLARED, String.class))
                .isEmpty();
    }

    @Test
    void findsAnnotatedMembers() {
        assertThat(ReflectionUtils.fieldsAnnotatedWith(Sub.class, Marker.class, ReflectionScope.ALL))
                .extracting(Field::getName)
                .containsExactlyInAnyOrder("own", "protectedField");
        assertThat(ReflectionUtils.methodsAnnotatedWith(Sub.class, Marker.class, ReflectionScope.ALL))
                .extracting(Method::getName)
                .containsExactly("subMethod");
    }

    @Test
    void listsSuperclassesAndInterfaces() {
        assertThat(ReflectionUtils.superclasses(Sub.class)).containsExactly(OtherPackageBase.class, Object.class);
        assertThat(ReflectionUtils.interfaces(Sub.class)).containsExactly(Named.class);
        assertThat(ReflectionUtils.superclasses(Object.class)).isEmpty();
    }

    static class HidingRoot {
        public int x;
    }

    static class HidingMiddle extends HidingRoot {
        private int x;
    }

    static class HidingLeaf extends HidingMiddle {}

    interface Base1 {
        default String greet() {
            return "base";
        }
    }

    interface Base2 extends Base1 {
        @Override
        default String greet() {
            return "specific";
        }
    }

    static class InterfaceParent implements Base2 {}

    static class InterfaceChild extends InterfaceParent implements Base1 {}

    static class GenericBase<T> {
        public void setValue(T value) {}

        private void secret() {}
    }

    static class GenericSub extends GenericBase<String> {
        @Override
        public void setValue(String value) {}

        private void secret() {}
    }

    @Test
    void privateFieldStillHidesFieldsFurtherUp() {
        assertThat(ReflectionUtils.fields(HidingLeaf.class, ReflectionScope.INHERITED))
                .extracting(Field::getName)
                .doesNotContain("x");
        assertThat(ReflectionUtils.findField(HidingLeaf.class, "x", ReflectionScope.ALL))
                .isEmpty();
    }

    @Test
    void inheritedMethodPrefersMostSpecificInterface() {
        assertThat(ReflectionUtils.findMethod(InterfaceChild.class, "greet", ReflectionScope.INHERITED))
                .get()
                .extracting(Method::getDeclaringClass)
                .isEqualTo(Base2.class);
    }

    @Test
    void genericOverrideReplacesErasedSuperclassMethod() {
        assertThat(ReflectionUtils.methods(GenericSub.class, ReflectionScope.HIERARCHY).stream()
                        .filter(method -> method.getName().equals("setValue")))
                .singleElement()
                .extracting(method -> method.getParameterTypes()[0])
                .isEqualTo(String.class);
        assertThat(ReflectionUtils.methods(GenericSub.class, ReflectionScope.INHERITED))
                .extracting(Method::getName)
                .doesNotContain("setValue");
    }

    @Test
    void privateMethodsOfDifferentClassesAreKeptSeparately() {
        assertThat(ReflectionUtils.methods(GenericSub.class, ReflectionScope.HIERARCHY).stream()
                        .filter(method -> method.getName().equals("secret")))
                .hasSize(2);
    }

    static class HiddenParent {
        String code;
        String other;
    }

    static class HiddenChild extends HiddenParent {
        static int code;
    }

    static class HiddenInstanceChild extends HiddenParent {
        int code;
    }

    static class NonPublicBase {
        public String getId() {
            return "id";
        }
    }

    public static class PublicDto extends NonPublicBase {}

    @Test
    void visibleInstanceFieldsDropFieldsHiddenByStaticOnes() {
        assertThat(ReflectionUtils.visibleInstanceFields(HiddenChild.class))
                .extracting(Field::getName)
                .containsExactly("other");
    }

    @Test
    void visibleInstanceFieldsKeepNearestHidingField() {
        var fields = ReflectionUtils.visibleInstanceFields(HiddenInstanceChild.class);

        assertThat(fields).extracting(Field::getName).containsExactly("code", "other");
        assertThat(fields.getFirst().getDeclaringClass()).isEqualTo(HiddenInstanceChild.class);
    }

    @Test
    void makeAccessibleReturnsSameObjectAndOpensPrivateMember() throws ReflectiveOperationException {
        var field = ReflectionUtils.findField(Sub.class, "own", ReflectionScope.DECLARED)
                .orElseThrow();

        assertThat(ReflectionUtils.makeAccessible(field)).isSameAs(field);
        assertThat(field.get(new Sub())).isNull();
    }

    @Test
    void visibilityBridgeDoesNotHideForwardedMethod() {
        assertThat(Stream.of(PublicDto.class.getDeclaredMethods()).anyMatch(Method::isBridge))
                .isTrue();
        assertThat(methodNames(PublicDto.class, ReflectionScope.HIERARCHY)).contains("getId");
        assertThat(methodNames(PublicDto.class, ReflectionScope.INHERITED)).contains("getId");
    }

    private static java.util.List<String> methodNames(Class<?> clazz, ReflectionScope scope) {
        return ReflectionUtils.methods(clazz, scope).stream()
                .map(Method::getName)
                .toList();
    }

    interface Handler<T> {
        default void handle(T value) {}
    }

    static class StringHandler implements Handler<String> {
        @Override
        public void handle(String value) {}
    }

    static class NonPublicOverloadBase {
        public void foo(Object value) {}
    }

    public static class OverloadDto extends NonPublicOverloadBase {
        public void foo(String value) {}
    }

    @Test
    void genericDefaultMethodOverriddenByConcreteTypeIsNotListedTwice() {
        assertThat(ReflectionUtils.methods(StringHandler.class, ReflectionScope.HIERARCHY).stream()
                        .filter(method -> method.getName().equals("handle")))
                .singleElement()
                .extracting(Method::getDeclaringClass)
                .isEqualTo(StringHandler.class);
    }

    @Test
    void visibilityBridgeIsNotMistakenForGenericBridgeWhenOverloadExists() {
        assertThat(Stream.of(OverloadDto.class.getDeclaredMethods()).anyMatch(Method::isBridge))
                .isTrue();
        assertThat(ReflectionUtils.methods(OverloadDto.class, ReflectionScope.HIERARCHY).stream()
                        .filter(method -> method.getName().equals("foo")))
                .hasSize(2);
        assertThat(ReflectionUtils.methods(OverloadDto.class, ReflectionScope.INHERITED).stream()
                        .filter(method -> method.getName().equals("foo")))
                .hasSize(1);
    }

    @Test
    void wrapMapsPrimitivesToWrappers() {
        assertThat(ReflectionUtils.wrap(int.class)).isEqualTo(Integer.class);
        assertThat(ReflectionUtils.wrap(String.class)).isEqualTo(String.class);
    }
}
