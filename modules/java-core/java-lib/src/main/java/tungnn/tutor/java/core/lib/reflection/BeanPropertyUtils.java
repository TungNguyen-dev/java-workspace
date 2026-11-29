package tungnn.tutor.java.core.lib.reflection;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class BeanPropertyUtils {

    private BeanPropertyUtils() {}

    public static List<BeanProperty> propertiesOf(Class<?> clazz) {
        return propertiesOf(clazz, MemberScope.ALL);
    }

    public static List<BeanProperty> propertiesOf(Class<?> clazz, MemberScope scope) {
        Objects.requireNonNull(clazz, "clazz must not be null");
        Objects.requireNonNull(scope, "scope must not be null");

        if (clazz.isRecord()) {
            return scope == MemberScope.INHERITED ? List.of() : recordProperties(clazz);
        }
        return beanProperties(clazz, scope);
    }

    private static List<BeanProperty> beanProperties(Class<?> clazz, MemberScope scope) {
        // Accessors are always searched across the whole class chain, so a property is scoped by where its field lives.
        // Property order follows getDeclaredFields(), which is only guaranteed to be declaration order for records.
        var methodsByName = ReflectionUtils.instanceMethods(clazz, MemberScope.HIERARCHY).stream()
                .collect(Collectors.groupingBy(Method::getName));

        return propertyFields(clazz, scope).stream()
                .map(field -> {
                    field.trySetAccessible();
                    return new BeanProperty(field, findGetter(field, methodsByName), findSetter(field, methodsByName));
                })
                .toList();
    }

    private static List<Field> propertyFields(Class<?> clazz, MemberScope scope) {
        return switch (scope) {
            case DECLARED -> ReflectionUtils.instanceFields(clazz, MemberScope.DECLARED);
            case INHERITED -> {
                var declared = ReflectionUtils.instanceFields(clazz, MemberScope.DECLARED);
                yield ReflectionUtils.instanceFields(clazz, MemberScope.HIERARCHY).stream()
                        .filter(field -> !declared.contains(field))
                        .toList();
            }
            case ALL, HIERARCHY -> ReflectionUtils.instanceFields(clazz, MemberScope.HIERARCHY);
        };
    }

    private static Method findGetter(Field field, Map<String, List<Method>> methodsByName) {
        var baseName = baseName(field);
        var names = isBoolean(field.getType()) ? List.of("is" + baseName, "get" + baseName) : List.of("get" + baseName);

        return names.stream()
                .flatMap(name -> methodsByName.getOrDefault(name, List.of()).stream())
                .filter(method ->
                        method.getParameterCount() == 0 && field.getType().isAssignableFrom(method.getReturnType()))
                .findFirst()
                .map(BeanPropertyUtils::accessible)
                .orElse(null);
    }

    private static Method findSetter(Field field, Map<String, List<Method>> methodsByName) {
        return methodsByName.getOrDefault("set" + baseName(field), List.of()).stream()
                .filter(method -> method.getParameterCount() == 1
                        && method.getParameterTypes()[0].isAssignableFrom(field.getType()))
                .findFirst()
                .map(BeanPropertyUtils::accessible)
                .orElse(null);
    }

    private static String baseName(Field field) {
        var name = field.getName();
        var prefixed = field.getType() == boolean.class
                && name.length() > 2
                && name.startsWith("is")
                && Character.isUpperCase(name.charAt(2));

        return prefixed ? name.substring(2) : capitalize(name);
    }

    private static boolean isBoolean(Class<?> type) {
        return type == boolean.class || type == Boolean.class;
    }

    private static Method accessible(Method method) {
        method.trySetAccessible();
        return method;
    }

    private static String capitalize(String value) {
        return value.isEmpty() ? value : Character.toUpperCase(value.charAt(0)) + value.substring(1);
    }

    private static List<BeanProperty> recordProperties(Class<?> clazz) {
        return Stream.of(clazz.getRecordComponents())
                .map(BeanPropertyUtils::toRecordProperty)
                .toList();
    }

    private static BeanProperty toRecordProperty(RecordComponent component) {
        try {
            var field = component.getDeclaringRecord().getDeclaredField(component.getName());
            field.trySetAccessible();
            return new BeanProperty(field, accessible(component.getAccessor()), null);
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException("Cannot resolve record field: " + component.getName(), e);
        }
    }

    public record BeanProperty(Field field, Method getter, Method setter) {

        public boolean readable() {
            return getter != null;
        }

        public boolean writable() {
            return setter != null;
        }

        public String name() {
            return field.getName();
        }

        public Class<?> type() {
            return field.getType();
        }
    }
}
