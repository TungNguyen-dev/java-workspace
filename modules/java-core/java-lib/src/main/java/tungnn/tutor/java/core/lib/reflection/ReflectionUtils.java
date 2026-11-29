package tungnn.tutor.java.core.lib.reflection;

import java.lang.annotation.Annotation;
import java.lang.reflect.Constructor;
import java.lang.reflect.Field;
import java.lang.reflect.InvocationTargetException;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
import java.lang.reflect.RecordComponent;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Stream;

public final class ReflectionUtils {

    private static final Map<Class<?>, Class<?>> PRIMITIVE_WRAPPERS = Map.of(
            boolean.class, Boolean.class,
            byte.class, Byte.class,
            char.class, Character.class,
            short.class, Short.class,
            int.class, Integer.class,
            long.class, Long.class,
            float.class, Float.class,
            double.class, Double.class);

    private ReflectionUtils() {}

    public static List<Class<?>> superclasses(Class<?> clazz) {
        Objects.requireNonNull(clazz, "clazz must not be null");

        var result = new ArrayList<Class<?>>();
        for (var type = clazz.getSuperclass(); type != null; type = type.getSuperclass()) {
            result.add(type);
        }
        return result;
    }

    public static Set<Class<?>> interfaces(Class<?> clazz) {
        Objects.requireNonNull(clazz, "clazz must not be null");

        var sources = new ArrayList<Class<?>>();
        sources.add(clazz);
        sources.addAll(superclasses(clazz));

        var queue = new ArrayDeque<Class<?>>();
        sources.forEach(source -> queue.addAll(Arrays.asList(source.getInterfaces())));

        var result = new LinkedHashSet<Class<?>>();
        while (!queue.isEmpty()) {
            var type = queue.poll();
            if (result.add(type)) {
                queue.addAll(Arrays.asList(type.getInterfaces()));
            }
        }
        return result;
    }

    public static List<Field> fields(Class<?> clazz, MemberScope scope) {
        Objects.requireNonNull(clazz, "clazz must not be null");
        Objects.requireNonNull(scope, "scope must not be null");

        return switch (scope) {
            case DECLARED -> declaredFields(clazz);
            case INHERITED -> inheritedFields(clazz);
            case ALL ->
                Stream.concat(declaredFields(clazz).stream(), inheritedFields(clazz).stream())
                        .toList();
            case HIERARCHY ->
                hierarchy(clazz).stream()
                        .flatMap(type -> declaredFields(type).stream())
                        .toList();
        };
    }

    public static List<Field> instanceFields(Class<?> clazz, MemberScope scope) {
        return fields(clazz, scope).stream()
                .filter(field -> !Modifier.isStatic(field.getModifiers()))
                .toList();
    }

    public static List<Field> staticFields(Class<?> clazz, MemberScope scope) {
        return fields(clazz, scope).stream()
                .filter(field -> Modifier.isStatic(field.getModifiers()))
                .toList();
    }

    public static List<Field> constants(Class<?> clazz, MemberScope scope) {
        return staticFields(clazz, scope).stream()
                .filter(field -> Modifier.isFinal(field.getModifiers()))
                .toList();
    }

    public static Optional<Field> findField(Class<?> clazz, String name, MemberScope scope) {
        Objects.requireNonNull(name, "name must not be null");

        var matches = fields(clazz, scope).stream()
                .filter(field -> field.getName().equals(name))
                .toList();
        return nearest(matches, scope);
    }

    public static List<Field> fieldsAnnotatedWith(
            Class<?> clazz, Class<? extends Annotation> annotation, MemberScope scope) {
        Objects.requireNonNull(annotation, "annotation must not be null");

        return fields(clazz, scope).stream()
                .filter(field -> field.isAnnotationPresent(annotation))
                .toList();
    }

    public static List<Method> methods(Class<?> clazz, MemberScope scope) {
        Objects.requireNonNull(clazz, "clazz must not be null");
        Objects.requireNonNull(scope, "scope must not be null");

        return switch (scope) {
            case DECLARED -> declaredMethods(clazz);
            case INHERITED -> inheritedMethods(clazz);
            case ALL ->
                Stream.concat(declaredMethods(clazz).stream(), inheritedMethods(clazz).stream())
                        .toList();
            case HIERARCHY -> hierarchyMethods(clazz);
        };
    }

    public static List<Method> instanceMethods(Class<?> clazz, MemberScope scope) {
        return methods(clazz, scope).stream()
                .filter(method -> !Modifier.isStatic(method.getModifiers()))
                .toList();
    }

    public static List<Method> staticMethods(Class<?> clazz, MemberScope scope) {
        return methods(clazz, scope).stream()
                .filter(method -> Modifier.isStatic(method.getModifiers()))
                .toList();
    }

    public static Optional<Method> findMethod(Class<?> clazz, String name, MemberScope scope, Class<?>... paramTypes) {
        Objects.requireNonNull(name, "name must not be null");

        var expected = paramTypes == null ? new Class<?>[0] : paramTypes;
        var matches = methods(clazz, scope).stream()
                .filter(method -> method.getName().equals(name) && Arrays.equals(method.getParameterTypes(), expected))
                .toList();
        return nearest(matches, scope);
    }

    public static List<Method> methodsAnnotatedWith(
            Class<?> clazz, Class<? extends Annotation> annotation, MemberScope scope) {
        Objects.requireNonNull(annotation, "annotation must not be null");

        return methods(clazz, scope).stream()
                .filter(method -> method.isAnnotationPresent(annotation))
                .toList();
    }

    public static <T> Constructor<T> findCanonicalConstructor(Class<T> clazz) {
        Objects.requireNonNull(clazz, "clazz must not be null");

        if (!clazz.isRecord()) {
            throw new IllegalArgumentException("Canonical constructor is only defined for records: " + clazz.getName());
        }

        var paramTypes = Stream.of(clazz.getRecordComponents())
                .map(RecordComponent::getType)
                .toArray(Class<?>[]::new);

        try {
            return clazz.getDeclaredConstructor(paramTypes);
        } catch (NoSuchMethodException e) {
            throw new IllegalArgumentException("Cannot find canonical constructor for: " + clazz.getName(), e);
        }
    }

    public static <T> T instantiate(Class<T> clazz, Object... args) {
        Objects.requireNonNull(clazz, "clazz must not be null");

        var arguments = args == null ? new Object[0] : args;
        var constructor = clazz.isRecord() ? findCanonicalConstructor(clazz) : findConstructor(clazz, arguments);
        constructor.trySetAccessible();

        try {
            return constructor.newInstance(arguments);
        } catch (InvocationTargetException e) {
            throw new IllegalStateException("Constructor failed for class: " + clazz.getName(), e.getCause());
        } catch (ReflectiveOperationException | IllegalArgumentException e) {
            throw new IllegalStateException("Failed to instantiate class: " + clazz.getName(), e);
        }
    }

    private static List<Field> declaredFields(Class<?> clazz) {
        // The JVM does not guarantee declaration order here; HotSpot happens to keep it, and only records are
        // guaranteed
        return Stream.of(clazz.getDeclaredFields())
                .filter(field -> !field.isSynthetic())
                .toList();
    }

    private static List<Field> inheritedFields(Class<?> clazz) {
        var seen = new HashSet<String>();
        declaredFields(clazz).forEach(field -> seen.add(field.getName()));

        var result = new ArrayList<Field>();
        for (var type : supertypes(clazz)) {
            for (var field : declaredFields(type)) {
                // A field with the same name hides the one from the supertype regardless of its type
                if (isInheritable(field.getModifiers(), type, clazz) && seen.add(field.getName())) {
                    result.add(field);
                }
            }
        }
        return result;
    }

    private static List<Method> declaredMethods(Class<?> clazz) {
        return Stream.of(clazz.getDeclaredMethods())
                .filter(method -> !method.isSynthetic() && !method.isBridge())
                .toList();
    }

    private static List<Method> inheritedMethods(Class<?> clazz) {
        var seen = new HashSet<String>();
        declaredMethods(clazz).forEach(method -> seen.add(signature(method)));

        var result = new ArrayList<Method>();
        for (var type : supertypes(clazz)) {
            for (var method : declaredMethods(type)) {
                var modifiers = method.getModifiers();
                // Static methods of an interface are not inherited (JLS 8.4.8)
                if (type.isInterface() && Modifier.isStatic(modifiers)) {
                    continue;
                }
                if (isInheritable(modifiers, type, clazz) && seen.add(signature(method))) {
                    result.add(method);
                }
            }
        }
        return result;
    }

    private static List<Method> hierarchyMethods(Class<?> clazz) {
        // Walking top-down lets a subclass declaration replace the overridden one
        var methods = new LinkedHashMap<String, Method>();
        for (var type : hierarchy(clazz)) {
            for (var method : declaredMethods(type)) {
                methods.put(signature(method), method);
            }
        }
        return List.copyOf(methods.values());
    }

    private static List<Class<?>> supertypes(Class<?> clazz) {
        var types = new ArrayList<Class<?>>(superclasses(clazz));
        types.addAll(interfaces(clazz));
        return types;
    }

    private static boolean isInheritable(int modifiers, Class<?> declaringType, Class<?> subtype) {
        if (Modifier.isPrivate(modifiers)) {
            return false;
        }
        var packagePrivate = !Modifier.isPublic(modifiers) && !Modifier.isProtected(modifiers);
        return !packagePrivate || declaringType.isInterface() || samePackage(declaringType, subtype);
    }

    private static boolean samePackage(Class<?> a, Class<?> b) {
        return a.getPackageName().equals(b.getPackageName()) && a.getClassLoader() == b.getClassLoader();
    }

    private static String signature(Method method) {
        return method.getName() + Arrays.toString(method.getParameterTypes());
    }

    private static <M> Optional<M> nearest(List<M> matches, MemberScope scope) {
        if (matches.isEmpty()) {
            return Optional.empty();
        }
        // HIERARCHY lists the topmost superclass first, so the nearest declaration comes last
        return Optional.of(scope == MemberScope.HIERARCHY ? matches.getLast() : matches.getFirst());
    }

    private static List<Class<?>> hierarchy(Class<?> clazz) {
        var types = new ArrayList<Class<?>>();
        for (Class<?> type = clazz; type != null && type != Object.class; type = type.getSuperclass()) {
            types.addFirst(type);
        }
        return types;
    }

    @SuppressWarnings("unchecked")
    private static <T> Constructor<T> findConstructor(Class<T> clazz, Object[] args) {
        var candidates = Stream.of(clazz.getDeclaredConstructors())
                .filter(constructor -> isApplicable(constructor, args))
                .map(constructor -> (Constructor<T>) constructor)
                .toList();

        if (candidates.isEmpty()) {
            throw new IllegalArgumentException(
                    "No constructor of " + clazz.getName() + " accepts " + args.length + " given argument(s)");
        }
        if (candidates.size() > 1) {
            throw new IllegalArgumentException(
                    "Ambiguous constructors of " + clazz.getName() + " for " + args.length + " given argument(s)");
        }
        return candidates.getFirst();
    }

    private static boolean isApplicable(Constructor<?> constructor, Object[] args) {
        var paramTypes = constructor.getParameterTypes();
        if (paramTypes.length != args.length) {
            return false;
        }
        for (int i = 0; i < paramTypes.length; i++) {
            if (!isCompatible(paramTypes[i], args[i])) {
                return false;
            }
        }
        return true;
    }

    private static boolean isCompatible(Class<?> paramType, Object arg) {
        if (arg == null) {
            return !paramType.isPrimitive();
        }
        var target = paramType.isPrimitive() ? PRIMITIVE_WRAPPERS.get(paramType) : paramType;
        return target.isInstance(arg);
    }
}
