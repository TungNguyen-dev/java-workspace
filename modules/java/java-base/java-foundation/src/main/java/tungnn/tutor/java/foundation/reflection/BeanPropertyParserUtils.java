package tungnn.tutor.java.foundation.reflection;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Collectors;
import java.util.stream.Stream;

public final class BeanPropertyParserUtils {

    private static final ClassValue<Map<BeanPropertyScope, List<BeanProperty>>> CACHE = new ClassValue<>() {
        @Override
        protected Map<BeanPropertyScope, List<BeanProperty>> computeValue(Class<?> type) {
            return new ConcurrentHashMap<>();
        }
    };

    private BeanPropertyParserUtils() {}

    public static List<BeanProperty> parse(Class<?> clazz) {
        return parse(clazz, BeanPropertyScope.ALL);
    }

    public static List<BeanProperty> parse(Class<?> clazz, BeanPropertyScope scope) {
        Objects.requireNonNull(clazz, "clazz must not be null");
        Objects.requireNonNull(scope, "scope must not be null");

        return CACHE.get(clazz)
                .computeIfAbsent(scope, key -> clazz.isRecord() ? parseRecord(clazz, key) : parseBean(clazz, key));
    }

    private static List<BeanProperty> parseRecord(Class<?> clazz, BeanPropertyScope scope) {
        if (scope == BeanPropertyScope.INHERITED) {
            return List.of();
        }
        return Stream.of(clazz.getRecordComponents())
                .map(BeanPropertyParserUtils::toRecordProperty)
                .toList();
    }

    private static BeanProperty toRecordProperty(RecordComponent component) {
        try {
            var field = component.getDeclaringRecord().getDeclaredField(component.getName());
            return new BeanProperty(
                    ReflectionUtils.makeAccessible(field),
                    ReflectionUtils.makeAccessible(component.getAccessor()),
                    null);
        } catch (NoSuchFieldException e) {
            throw new IllegalStateException("Cannot resolve record field: " + component.getName(), e);
        }
    }

    private static List<BeanProperty> parseBean(Class<?> clazz, BeanPropertyScope scope) {
        // Accessors are always searched across the whole class chain, so a property is scoped by where its field lives.
        // Property order follows getDeclaredFields(), which is only guaranteed to be declaration order for records.
        var methodsByName = ReflectionUtils.instanceMethods(clazz, ReflectionScope.HIERARCHY).stream()
                .collect(Collectors.groupingBy(Method::getName));

        return propertyFields(clazz, scope).stream()
                .map(field -> new BeanProperty(
                        ReflectionUtils.makeAccessible(field),
                        findGetter(field, methodsByName),
                        findSetter(field, methodsByName)))
                .toList();
    }

    private static List<Field> propertyFields(Class<?> clazz, BeanPropertyScope scope) {
        var declared = ReflectionUtils.instanceFields(clazz, ReflectionScope.DECLARED);
        if (scope == BeanPropertyScope.DECLARED) {
            return declared;
        }

        var visible = ReflectionUtils.visibleInstanceFields(clazz);
        if (scope != BeanPropertyScope.INHERITED) {
            return visible;
        }

        var declaredFields = new HashSet<>(declared);
        return visible.stream().filter(field -> !declaredFields.contains(field)).toList();
    }

    private static Method findGetter(Field field, Map<String, List<Method>> methodsByName) {
        var baseName = baseName(field);
        var names = isBoolean(field.getType()) ? List.of("is" + baseName, "get" + baseName) : List.of("get" + baseName);

        return names.stream()
                .flatMap(name -> methodsByName.getOrDefault(name, List.of()).stream())
                .filter(method ->
                        method.getParameterCount() == 0 && field.getType().isAssignableFrom(method.getReturnType()))
                .findFirst()
                .map(ReflectionUtils::makeAccessible)
                .orElse(null);
    }

    private static Method findSetter(Field field, Map<String, List<Method>> methodsByName) {
        var candidates = methodsByName.getOrDefault("set" + baseName(field), List.of()).stream()
                .filter(method -> method.getParameterCount() == 1 && accepts(method.getParameterTypes()[0], field))
                .toList();

        // An exact parameter type wins, otherwise the most specific accepting type, so the choice never depends on
        // the order in which the JVM lists the methods
        return candidates.stream()
                .filter(method -> method.getParameterTypes()[0] == field.getType())
                .findFirst()
                .or(() -> candidates.stream()
                        .filter(method -> candidates.stream()
                                .allMatch(other ->
                                        other.getParameterTypes()[0].isAssignableFrom(method.getParameterTypes()[0])))
                        .findFirst())
                .map(ReflectionUtils::makeAccessible)
                .orElse(null);
    }

    private static boolean accepts(Class<?> parameterType, Field field) {
        // A primitive parameter cannot take the null a wrapper field may hold, so it only fits the same primitive field
        if (parameterType.isPrimitive()) {
            return parameterType == field.getType();
        }
        return parameterType.isAssignableFrom(ReflectionUtils.wrap(field.getType()));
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

    private static String capitalize(String value) {
        return value.isEmpty() ? value : Character.toUpperCase(value.charAt(0)) + value.substring(1);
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
