package com.msp.cache.writethrough;

import java.util.Objects;
import java.util.Optional;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * Backing store contract for {@link WriteThroughCache}.
 *
 * @param <K> key type
 * @param <V> value type
 */
public interface WriteThroughStore<K, V> {

    /**
     * Loads a value from the authoritative backing store on a cache miss.
     *
     * @param key lookup key
     * @return loaded value if present in the backing store
     */
    Optional<V> load(K key);

    /**
     * Synchronously persists a key-value pair to the authoritative backing store.
     *
     * @param key   entry key
     * @param value entry value
     */
    void write(K key, V value);

    /**
     * Synchronously deletes a key from the authoritative backing store.
     *
     * @param key entry key
     */
    void delete(K key);

    /**
     * Creates a {@link WriteThroughStore} from lambda callbacks.
     */
    static <K, V> WriteThroughStore<K, V> of(
            Function<K, Optional<V>> loader,
            BiConsumer<K, V> writer,
            Consumer<K> deleter
    ) {
        Objects.requireNonNull(loader, "loader must not be null");
        Objects.requireNonNull(writer, "writer must not be null");
        Objects.requireNonNull(deleter, "deleter must not be null");
        return new WriteThroughStore<>() {
            @Override
            public Optional<V> load(K key) {
                return loader.apply(key);
            }

            @Override
            public void write(K key, V value) {
                writer.accept(key, value);
            }

            @Override
            public void delete(K key) {
                deleter.accept(key);
            }
        };
    }
}
