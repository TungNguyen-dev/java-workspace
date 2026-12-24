package tungnn.tutor.java.foundation.reflection;

import java.lang.annotation.Annotation;
import java.lang.reflect.AccessibleObject;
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
import java.util.stream.Collectors;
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

    private static final Map<Class<?>, Class<?>> WRAPPER_PRIMITIVES = PRIMITIVE_WRAPPERS.entrySet().stream()
            .collect(Collectors.toUnmodifiableMap(Map.Entry::getValue, Map.Entry::getKey));

    private static final Map<Class<?>, Set<Class<?>>> WIDENING = Map.of(
            boolean.class, Set.of(),
            byte.class, Set.of(short.class, int.class, long.class, float.class, double.class),
            char.class, Set.of(int.class, long.class, float.class, double.class),
            short.class, Set.of(int.class, long.class, float.class, double.class),
            int.class, Set.of(long.class, float.class, double.class),
            long.class, Set.of(float.class, double.class),
            float.class, Set.of(double.class),
            double.class, Set.of());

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

        return interfacesOf(clazz, superclasses(clazz));
    }

    private static Set<Class<?>> interfacesOf(Class<?> clazz, List<Class<?>> superclasses) {
        var sources = new ArrayList<Class<?>>();
        sources.add(clazz);
        sources.addAll(superclasses);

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

    public static List<Field> fields(Class<?> clazz, ReflectionScope scope) {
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

    public static List<Field> instanceFields(Class<?> clazz, ReflectionScope scope) {
        return fields(clazz, scope).stream()
                .filter(field -> !Modifier.isStatic(field.getModifiers()))
                .toList();
    }

    public static List<Field> staticFields(Class<?> clazz, ReflectionScope scope) {
        return fields(clazz, scope).stream()
                .filter(field -> Modifier.isStatic(field.getModifiers()))
                .toList();
    }

    public static List<Field> constants(Class<?> clazz, ReflectionScope scope) {
        return staticFields(clazz, scope).stream()
                .filter(field -> Modifier.isFinal(field.getModifiers()))
                .toList();
    }

    public static Optional<Field> findField(Class<?> clazz, String name, ReflectionScope scope) {
        Objects.requireNonNull(name, "name must not be null");

        var matches = fields(clazz, scope).stream()
                .filter(field -> field.getName().equals(name))
                .toList();
        return nearest(matches, scope);
    }

    public static List<Field> fieldsAnnotatedWith(
            Class<?> clazz, Class<? extends Annotation> annotation, ReflectionScope scope) {
        Objects.requireNonNull(annotation, "annotation must not be null");

        return fields(clazz, scope).stream()
                .filter(field -> field.isAnnotationPresent(annotation))
                .toList();
    }

    public static List<Method> methods(Class<?> clazz, ReflectionScope scope) {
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

    public static List<Method> instanceMethods(Class<?> clazz, ReflectionScope scope) {
        return methods(clazz, scope).stream()
                .filter(method -> !Modifier.isStatic(method.getModifiers()))
                .toList();
    }

    public static List<Method> staticMethods(Class<?> clazz, ReflectionScope scope) {
        return methods(clazz, scope).stream()
                .filter(method -> Modifier.isStatic(method.getModifiers()))
                .toList();
    }

    public static Optional<Method> findMethod(
            Class<?> clazz, String name, ReflectionScope scope, Class<?>... paramTypes) {
        Objects.requireNonNull(name, "name must not be null");

        var expected = paramTypes == null ? new Class<?>[0] : paramTypes;
        var matches = methods(clazz, scope).stream()
                .filter(method -> method.getName().equals(name) && Arrays.equals(method.getParameterTypes(), expected))
                .toList();
        return nearest(matches, scope);
    }

    public static List<Method> methodsAnnotatedWith(
            Class<?> clazz, Class<? extends Annotation> annotation, ReflectionScope scope) {
        Objects.requireNonNull(annotation, "annotation must not be null");

        return methods(clazz, scope).stream()
                .filter(method -> method.isAnnotationPresent(annotation))
                .toList();
    }

    public static List<Field> visibleInstanceFields(Class<?> clazz) {
        Objects.requireNonNull(clazz, "clazz must not be null");

        // A field hides a same-named superclass field regardless of type or modifiers, so the nearest one is kept in
        // the position of the field it hides
        var nearest = new LinkedHashMap<String, Field>();
        fields(clazz, ReflectionScope.HIERARCHY).forEach(field -> nearest.put(field.getName(), field));
        return nearest.values().stream()
                .filter(field -> !Modifier.isStatic(field.getModifiers()))
                .toList();
    }

    public static Class<?> wrap(Class<?> type) {
        Objects.requireNonNull(type, "type must not be null");

        return PRIMITIVE_WRAPPERS.getOrDefault(type, type);
    }

    public static <T extends AccessibleObject> T makeAccessible(T object) {
        Objects.requireNonNull(object, "object must not be null");

        object.trySetAccessible();
        return object;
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
        makeAccessible(constructor);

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
                if (seen.add(field.getName()) && isInheritable(field.getModifiers(), type, clazz)) {
                    result.add(field);
                }
            }
        }
        return result;
    }

    private static List<Method> declaredMethods(Class<?> clazz) {
        return realMethods(clazz.getDeclaredMethods());
    }

    private static List<Method> realMethods(Method[] methods) {
        return Stream.of(methods)
                .filter(method -> !method.isSynthetic() && !method.isBridge())
                .toList();
    }

    private static List<Method> inheritedMethods(Class<?> clazz) {
        var declared = clazz.getDeclaredMethods();
        var declaredReal = realMethods(declared);
        var seen = new HashSet<String>();
        declaredReal.forEach(method -> seen.add(signature(method)));
        seen.addAll(bridgeSignatures(clazz, declared, declaredReal));

        var result = new ArrayList<Method>();
        var interfaceMethods = new LinkedHashMap<String, Method>();
        for (var type : supertypes(clazz)) {
            var typeMethods = type.getDeclaredMethods();
            var real = realMethods(typeMethods);
            for (var method : real) {
                var signature = signature(method);
                if (seen.contains(signature) || !isInheritableMethod(method, type, clazz)) {
                    continue;
                }
                if (type.isInterface()) {
                    mergeMostSpecific(interfaceMethods, signature, method);
                } else {
                    seen.add(signature);
                    result.add(method);
                }
            }
            if (!type.isInterface()) {
                seen.addAll(bridgeSignatures(type, typeMethods, real));
            }
        }
        result.addAll(interfaceMethods.values());
        return result;
    }

    private static List<Method> hierarchyMethods(Class<?> clazz) {
        // Walking top-down lets a subclass declaration replace the overridden one
        var methods = new LinkedHashMap<String, Method>();
        var hiddenByBridges = new HashSet<String>();
        for (var type : hierarchy(clazz)) {
            var typeMethods = type.getDeclaredMethods();
            var real = realMethods(typeMethods);
            // A bridge method carries the erased signature of the generic method it overrides in a superclass
            var bridged = bridgeSignatures(type, typeMethods, real);
            bridged.forEach(methods::remove);
            hiddenByBridges.addAll(bridged);
            for (var method : real) {
                // Private methods never override each other, so they are keyed per declaring class
                var key = Modifier.isPrivate(method.getModifiers())
                        ? type.getName() + "#" + signature(method)
                        : signature(method);
                methods.put(key, method);
            }
        }

        // Defaults are only dropped after merging, so an abstract re-declaration in a sub-interface still hides them
        var interfaceMethods = new LinkedHashMap<String, Method>();
        for (var type : interfacesOf(clazz, superclasses(clazz))) {
            for (var method : declaredMethods(type)) {
                if (isInheritableMethod(method, type, clazz)) {
                    mergeMostSpecific(interfaceMethods, signature(method), method);
                }
            }
        }
        interfaceMethods.forEach((signature, method) -> {
            if (method.isDefault() && !hiddenByBridges.contains(signature)) {
                methods.putIfAbsent(signature, method);
            }
        });
        return List.copyOf(methods.values());
    }

    private static void mergeMostSpecific(Map<String, Method> methods, String signature, Method method) {
        // Interfaces are not visited most-specific first, so the sub-interface declaration has to win
        methods.merge(
                signature,
                method,
                (current, candidate) -> current.getDeclaringClass().isAssignableFrom(candidate.getDeclaringClass())
                        ? candidate
                        : current);
    }

    private static Set<String> bridgeSignatures(Class<?> owner, Method[] methods, List<Method> real) {
        return Stream.of(methods)
                .filter(Method::isBridge)
                .filter(bridge -> isOverrideBridge(owner, bridge, real))
                .map(ReflectionUtils::signature)
                .collect(Collectors.toSet());
    }

    private static boolean isOverrideBridge(Class<?> owner, Method bridge, List<Method> real) {
        // A visibility bridge has no real method behind it and must not hide the method it forwards to, even when an
        // unrelated overload with narrower parameters exists
        if (real.stream().anyMatch(method -> hasSameParameters(method, bridge))) {
            return true;
        }
        return overridesGenericMethod(owner, bridge) && real.stream().anyMatch(method -> narrows(method, bridge));
    }

    private static boolean hasSameParameters(Method method, Method bridge) {
        return method.getName().equals(bridge.getName())
                && Arrays.equals(method.getParameterTypes(), bridge.getParameterTypes());
    }

    private static boolean overridesGenericMethod(Class<?> owner, Method bridge) {
        return supertypes(owner).stream()
                .flatMap(type -> Stream.of(type.getDeclaredMethods()))
                .filter(method -> !Modifier.isPrivate(method.getModifiers()) && hasSameParameters(method, bridge))
                .anyMatch(method -> !Arrays.equals(method.getGenericParameterTypes(), method.getParameterTypes()));
    }

    private static boolean narrows(Method method, Method bridge) {
        if (!method.getName().equals(bridge.getName()) || method.getParameterCount() != bridge.getParameterCount()) {
            return false;
        }
        var bridgeTypes = bridge.getParameterTypes();
        var methodTypes = method.getParameterTypes();
        for (int i = 0; i < bridgeTypes.length; i++) {
            if (!bridgeTypes[i].isAssignableFrom(methodTypes[i])) {
                return false;
            }
        }
        return true;
    }

    private static List<Class<?>> supertypes(Class<?> clazz) {
        var superclasses = superclasses(clazz);
        var types = new ArrayList<Class<?>>(superclasses);
        types.addAll(interfacesOf(clazz, superclasses));
        return types;
    }

    private static boolean isInheritableMethod(Method method, Class<?> declaringType, Class<?> subtype) {
        // Static methods of an interface are not inherited (JLS 8.4.8)
        if (declaringType.isInterface() && Modifier.isStatic(method.getModifiers())) {
            return false;
        }
        return isInheritable(method.getModifiers(), declaringType, subtype);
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

    private static <M> Optional<M> nearest(List<M> matches, ReflectionScope scope) {
        if (matches.isEmpty()) {
            return Optional.empty();
        }
        // HIERARCHY lists the topmost superclass first, so the nearest declaration comes last
        return Optional.of(scope == ReflectionScope.HIERARCHY ? matches.getLast() : matches.getFirst());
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
        var constructors = Stream.of(clazz.getDeclaredConstructors())
                .map(constructor -> (Constructor<T>) constructor)
                .toList();

        // Like Java overload resolution, candidates that need no unboxing are preferred over those that do
        var candidates = applicable(constructors, args, false);
        if (candidates.isEmpty()) {
            candidates = applicable(constructors, args, true);
        }
        if (candidates.isEmpty()) {
            throw new IllegalArgumentException(
                    "No constructor of " + clazz.getName() + " accepts " + args.length + " given argument(s)");
        }

        var all = candidates;
        var mostSpecific = all.stream()
                .filter(candidate ->
                        all.stream().allMatch(other -> other == candidate || isMoreSpecific(candidate, other)))
                .toList();
        if (mostSpecific.size() != 1) {
            throw new IllegalArgumentException(
                    "Ambiguous constructors of " + clazz.getName() + " for " + args.length + " given argument(s)");
        }
        return mostSpecific.getFirst();
    }

    private static <T> List<Constructor<T>> applicable(
            List<Constructor<T>> constructors, Object[] args, boolean allowUnboxing) {
        return constructors.stream()
                .filter(constructor -> isApplicable(constructor, args, allowUnboxing))
                .toList();
    }

    private static boolean isApplicable(Constructor<?> constructor, Object[] args, boolean allowUnboxing) {
        var paramTypes = constructor.getParameterTypes();
        if (paramTypes.length != args.length) {
            return false;
        }
        for (int i = 0; i < paramTypes.length; i++) {
            if (!isCompatible(paramTypes[i], args[i], allowUnboxing)) {
                return false;
            }
        }
        return true;
    }

    private static boolean isCompatible(Class<?> paramType, Object arg, boolean allowUnboxing) {
        if (!paramType.isPrimitive()) {
            return arg == null || paramType.isInstance(arg);
        }
        if (!allowUnboxing || arg == null) {
            return false;
        }
        var argPrimitive = WRAPPER_PRIMITIVES.get(arg.getClass());
        return argPrimitive != null
                && (argPrimitive == paramType || WIDENING.get(argPrimitive).contains(paramType));
    }

    private static boolean isMoreSpecific(Constructor<?> candidate, Constructor<?> other) {
        var candidateTypes = candidate.getParameterTypes();
        var otherTypes = other.getParameterTypes();
        for (int i = 0; i < candidateTypes.length; i++) {
            if (!isMoreSpecific(candidateTypes[i], otherTypes[i])) {
                return false;
            }
        }
        return true;
    }

    private static boolean isMoreSpecific(Class<?> type, Class<?> other) {
        if (type.isPrimitive() != other.isPrimitive()) {
            return false;
        }
        if (type.isPrimitive()) {
            return type == other || WIDENING.get(type).contains(other);
        }
        return other.isAssignableFrom(type);
    }
}
