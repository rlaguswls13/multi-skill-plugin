package com.msp.dsl.propnav;

import java.lang.reflect.Array;
import java.lang.reflect.Method;
import java.lang.reflect.RecordComponent;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;

/**
 * Safe SpEL-style object/Map/List/Array graph path navigator in pure Java 21.
 *
 * <p>Supports dotted property paths ({@code a.b[0].c?.d}), null-safe navigation ({@code ?.}),
 * list/array indexing ({@code [0]}), bracket map keys ({@code ['key']}), Java {@code record}
 * components, JavaBean getters ({@code getX}/{@code isX}), and default fallback values.</p>
 */
public final class PropertyNavigator {

    private PropertyNavigator() {
    }

    public static PropertyPath parse(String path) {
        return PropertyPath.parse(path);
    }

    public static Object get(Object root, String path) {
        return get(root, PropertyPath.parse(path));
    }

    public static Object get(Object root, PropertyPath path) {
        Objects.requireNonNull(path, "PropertyPath must not be null");
        Object current = root;
        boolean nullSafeChain = false;

        for (PropertyPath.Step step : path.steps()) {
            if (current == null) {
                if (step.nullSafe() || nullSafeChain) {
                    return null;
                }
                throw new PropertyNavigationException(
                        "Cannot navigate step " + formatStep(step) + " on null in path '" + path.rawPath() + "'");
            }
            if (step.nullSafe()) {
                nullSafeChain = true;
            }
            if (step instanceof PropertyPath.PropertyStep ps) {
                current = readProperty(current, ps.name(), ps.nullSafe());
            } else if (step instanceof PropertyPath.IndexStep is) {
                current = readIndex(current, is.index(), is.nullSafe());
            } else if (step instanceof PropertyPath.MapKeyStep mk) {
                current = readMapKey(current, mk.key(), mk.nullSafe());
            }
        }
        return current;
    }

    public static Optional<Object> find(Object root, String path) {
        return Optional.ofNullable(get(root, path));
    }

    public static Optional<Object> find(Object root, PropertyPath path) {
        return Optional.ofNullable(get(root, path));
    }

    @SuppressWarnings("unchecked")
    public static <T> T getOrDefault(Object root, String path, T defaultValue) {
        Object val = get(root, path);
        return val == null ? defaultValue : (T) val;
    }

    public static <T> Optional<T> findAs(Object root, String path, Class<T> type) {
        Objects.requireNonNull(type, "Target type must not be null");
        Object val = get(root, path);
        if (val == null) {
            return Optional.empty();
        }
        if (!type.isInstance(val)) {
            throw new PropertyNavigationException(
                    "Expected type " + type.getSimpleName() + " at path '" + path +
                            "', got " + val.getClass().getSimpleName());
        }
        return Optional.of(type.cast(val));
    }

    private static Object readProperty(Object target, String name, boolean nullSafe) {
        if (target instanceof Map<?, ?> map) {
            return map.get(name);
        }
        Class<?> cls = target.getClass();
        if (cls.isRecord()) {
            for (RecordComponent rc : cls.getRecordComponents()) {
                if (rc.getName().equals(name)) {
                    try {
                        Method accessor = rc.getAccessor();
                        accessor.trySetAccessible();
                        return accessor.invoke(target);
                    } catch (ReflectiveOperationException e) {
                        throw new PropertyNavigationException("Failed to read record component '" + name + "'", e);
                    }
                }
            }
        }
        String cap = Character.toUpperCase(name.charAt(0)) + name.substring(1);
        for (String getter : new String[]{"get" + cap, "is" + cap}) {
            if ("getClass".equals(getter)) {
                continue;
            }
            try {
                Method m = cls.getMethod(getter);
                if (m.getDeclaringClass() != Object.class && m.getParameterCount() == 0) {
                    return m.invoke(target);
                }
            } catch (NoSuchMethodException ignored) {
                // try next
            } catch (ReflectiveOperationException e) {
                throw new PropertyNavigationException("Failed to invoke getter '" + getter + "'", e);
            }
        }
        if (nullSafe) {
            return null;
        }
        throw new PropertyNavigationException("Property '" + name + "' not found on type " + cls.getSimpleName());
    }

    private static Object readMapKey(Object target, String key, boolean nullSafe) {
        if (target instanceof Map<?, ?> map) {
            return map.get(key);
        }
        return readProperty(target, key, nullSafe);
    }

    private static Object readIndex(Object target, int index, boolean nullSafe) {
        if (target instanceof List<?> list) {
            int resolved = index < 0 ? list.size() + index : index;
            if (resolved < 0 || resolved >= list.size()) {
                if (nullSafe) {
                    return null;
                }
                throw new PropertyNavigationException("List index out of bounds: " + index + " (size=" + list.size() + ")");
            }
            return list.get(resolved);
        }
        if (target.getClass().isArray()) {
            int len = Array.getLength(target);
            int resolved = index < 0 ? len + index : index;
            if (resolved < 0 || resolved >= len) {
                if (nullSafe) {
                    return null;
                }
                throw new PropertyNavigationException("Array index out of bounds: " + index + " (length=" + len + ")");
            }
            return Array.get(target, resolved);
        }
        if (nullSafe) {
            return null;
        }
        throw new PropertyNavigationException("Cannot index into type " + target.getClass().getSimpleName());
    }

    private static String formatStep(PropertyPath.Step step) {
        if (step instanceof PropertyPath.PropertyStep ps) {
            return "." + ps.name();
        }
        if (step instanceof PropertyPath.IndexStep is) {
            return "[" + is.index() + "]";
        }
        if (step instanceof PropertyPath.MapKeyStep mk) {
            return "['" + mk.key() + "']";
        }
        return step.toString();
    }
}
