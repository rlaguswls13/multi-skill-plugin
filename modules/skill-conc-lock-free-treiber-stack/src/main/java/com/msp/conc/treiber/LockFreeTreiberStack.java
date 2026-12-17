package com.msp.conc.treiber;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Pure Java Lock-Free Treiber LIFO Stack using non-blocking CAS loops.
 */
public final class LockFreeTreiberStack<T> {

    private record Node<T>(T value, Node<T> next) {}

    private final AtomicReference<Node<T>> top = new AtomicReference<>();
    private final AtomicInteger size = new AtomicInteger();

    public void push(T item) {
        Objects.requireNonNull(item, "item");
        while (true) {
            Node<T> oldHead = top.get();
            Node<T> newHead = new Node<>(item, oldHead);
            if (top.compareAndSet(oldHead, newHead)) {
                size.incrementAndGet();
                return;
            }
        }
    }

    public Optional<T> pop() {
        while (true) {
            Node<T> oldHead = top.get();
            if (oldHead == null) {
                return Optional.empty();
            }
            if (top.compareAndSet(oldHead, oldHead.next())) {
                size.decrementAndGet();
                return Optional.of(oldHead.value());
            }
        }
    }

    public Optional<T> peek() {
        Node<T> head = top.get();
        return head == null ? Optional.empty() : Optional.of(head.value());
    }

    public boolean isEmpty() {
        return top.get() == null;
    }

    public int size() {
        return size.get();
    }
}
