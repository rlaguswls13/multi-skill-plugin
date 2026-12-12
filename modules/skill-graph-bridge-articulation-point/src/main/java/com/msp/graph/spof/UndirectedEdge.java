package com.msp.graph.spof;

import java.util.Objects;

/**
 * Immutable undirected edge between {@code u} and {@code v}.
 *
 * <p>Equality and hash code are symmetric: {@code UndirectedEdge(a, b)} equals {@code UndirectedEdge(b, a)}.
 *
 * @param <T> node identifier type
 */
public final class UndirectedEdge<T> {

    private final T u;
    private final T v;

    public UndirectedEdge(T u, T v) {
        this.u = Objects.requireNonNull(u, "Endpoint u must not be null");
        this.v = Objects.requireNonNull(v, "Endpoint v must not be null");
    }

    public T u() {
        return u;
    }

    public T v() {
        return v;
    }

    @Override
    public boolean equals(Object obj) {
        if (this == obj) {
            return true;
        }
        if (!(obj instanceof UndirectedEdge<?> other)) {
            return false;
        }
        return (u.equals(other.u) && v.equals(other.v))
                || (u.equals(other.v) && v.equals(other.u));
    }

    @Override
    public int hashCode() {
        return u.hashCode() + v.hashCode();
    }

    @Override
    public String toString() {
        return "(" + u + " -- " + v + ")";
    }
}
