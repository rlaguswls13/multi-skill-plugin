package com.msp.test.propcheck;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Random;
import java.util.Set;

/**
 * Built-in seedable {@link Generator} implementations with binary-search integer shrinking
 * and substring / list element removal shrinking.
 */
public final class Generators {

    public static final String DEFAULT_ALPHABET =
            "abcdefghijklmnopqrstuvwxyzABCDEFGHIJKLMNOPQRSTUVWXYZ0123456789";

    private Generators() {
    }

    /**
     * Uniform integer generator in {@code [min, max]} with binary-search shrinking toward
     * {@code 0} (when {@code 0} is in range) or the nearest bound to {@code 0}.
     */
    public static Generator<Integer> ints(int min, int max) {
        if (min > max) {
            throw new IllegalArgumentException("min (" + min + ") must be <= max (" + max + ")");
        }
        int origin = (min <= 0 && max >= 0) ? 0 : (min > 0 ? min : max);
        return new Generator<>() {
            @Override
            public Integer generate(Random random) {
                long span = (long) max - (long) min + 1L;
                if (span <= Integer.MAX_VALUE) {
                    return min + random.nextInt((int) span);
                }
                long r = Math.floorMod(random.nextLong(), span);
                return (int) (min + r);
            }

            @Override
            public List<Integer> shrink(Integer value) {
                if (value == null || value == origin) {
                    return List.of();
                }
                Set<Integer> candidates = new LinkedHashSet<>();
                candidates.add(origin);
                long diff = (long) value - (long) origin;
                // Binary-search halving steps toward origin
                long step = diff / 2L;
                while (step != 0L) {
                    int candidate = (int) (value - step);
                    if (candidate >= min && candidate <= max && candidate != value) {
                        candidates.add(candidate);
                    }
                    step /= 2L;
                }
                // Unit step toward origin guarantees reaching the exact boundary
                int oneCloser = value > origin ? value - 1 : value + 1;
                if (oneCloser >= min && oneCloser <= max && oneCloser != value) {
                    candidates.add(oneCloser);
                }
                return new ArrayList<>(candidates);
            }
        };
    }

    /**
     * Seedable alphanumeric string generator in length range {@code [minLength, maxLength]}.
     */
    public static Generator<String> strings(int minLength, int maxLength) {
        return strings(minLength, maxLength, DEFAULT_ALPHABET);
    }

    /**
     * Seedable string generator using a custom alphabet with substring removal and
     * character simplification shrinking.
     */
    public static Generator<String> strings(int minLength, int maxLength, String alphabet) {
        if (minLength < 0 || maxLength < minLength) {
            throw new IllegalArgumentException("Invalid length bounds: [" + minLength + ", " + maxLength + "]");
        }
        Objects.requireNonNull(alphabet, "alphabet must not be null");
        if (alphabet.isEmpty()) {
            throw new IllegalArgumentException("alphabet must not be empty");
        }
        char simplestChar = alphabet.charAt(0);
        return new Generator<>() {
            @Override
            public String generate(Random random) {
                int len = minLength + random.nextInt(maxLength - minLength + 1);
                StringBuilder sb = new StringBuilder(len);
                for (int i = 0; i < len; i++) {
                    sb.append(alphabet.charAt(random.nextInt(alphabet.length())));
                }
                return sb.toString();
            }

            @Override
            public List<String> shrink(String value) {
                if (value == null || value.isEmpty()) {
                    return List.of();
                }
                Set<String> candidates = new LinkedHashSet<>();
                int len = value.length();
                if (len > minLength) {
                    if (minLength == 0) {
                        candidates.add("");
                    } else {
                        candidates.add(value.substring(0, minLength));
                    }
                    // Halving removals (binary-search style length reduction)
                    int half = len / 2;
                    if (half >= minLength && half < len) {
                        candidates.add(value.substring(0, half));
                        candidates.add(value.substring(len - half));
                    }
                    // Single-character removal
                    for (int i = 0; i < len; i++) {
                        if (len - 1 >= minLength) {
                            candidates.add(value.substring(0, i) + value.substring(i + 1));
                        }
                    }
                }
                // Simplify characters toward simplestChar
                for (int i = 0; i < len; i++) {
                    char c = value.charAt(i);
                    if (c != simplestChar) {
                        candidates.add(value.substring(0, i) + simplestChar + value.substring(i + 1));
                    }
                }
                candidates.remove(value);
                return new ArrayList<>(candidates);
            }
        };
    }

    /**
     * Seedable list generator with element-removal (halving and single-element) and
     * element-level recursive shrinking.
     */
    public static <T> Generator<List<T>> lists(Generator<T> elementGenerator, int minSize, int maxSize) {
        Objects.requireNonNull(elementGenerator, "elementGenerator must not be null");
        if (minSize < 0 || maxSize < minSize) {
            throw new IllegalArgumentException("Invalid size bounds: [" + minSize + ", " + maxSize + "]");
        }
        return new Generator<>() {
            @Override
            public List<T> generate(Random random) {
                int size = minSize + random.nextInt(maxSize - minSize + 1);
                List<T> list = new ArrayList<>(size);
                for (int i = 0; i < size; i++) {
                    list.add(elementGenerator.generate(random));
                }
                return Collections.unmodifiableList(list);
            }

            @Override
            public List<List<T>> shrink(List<T> value) {
                if (value == null || value.isEmpty()) {
                    return List.of();
                }
                Set<List<T>> candidates = new LinkedHashSet<>();
                int size = value.size();
                if (size > minSize) {
                    if (minSize == 0) {
                        candidates.add(List.of());
                    } else {
                        candidates.add(List.copyOf(value.subList(0, minSize)));
                    }
                    int half = size / 2;
                    if (half >= minSize && half < size) {
                        candidates.add(List.copyOf(value.subList(0, half)));
                        candidates.add(List.copyOf(value.subList(size - half, size)));
                    }
                    for (int i = 0; i < size; i++) {
                        if (size - 1 >= minSize) {
                            List<T> without = new ArrayList<>(size - 1);
                            without.addAll(value.subList(0, i));
                            without.addAll(value.subList(i + 1, size));
                            candidates.add(Collections.unmodifiableList(without));
                        }
                    }
                }
                // Shrink individual elements
                for (int i = 0; i < size; i++) {
                    List<T> shrunkElems = elementGenerator.shrink(value.get(i));
                    for (T shrunkElem : shrunkElems) {
                        List<T> copy = new ArrayList<>(value);
                        copy.set(i, shrunkElem);
                        candidates.add(Collections.unmodifiableList(copy));
                    }
                }
                candidates.remove(value);
                return new ArrayList<>(candidates);
            }
        };
    }

    /**
     * Seedable boolean generator shrinking {@code true} to {@code false}.
     */
    public static Generator<Boolean> booleans() {
        return new Generator<>() {
            @Override
            public Boolean generate(Random random) {
                return random.nextBoolean();
            }

            @Override
            public List<Boolean> shrink(Boolean value) {
                return Boolean.TRUE.equals(value) ? List.of(Boolean.FALSE) : List.of();
            }
        };
    }
}
