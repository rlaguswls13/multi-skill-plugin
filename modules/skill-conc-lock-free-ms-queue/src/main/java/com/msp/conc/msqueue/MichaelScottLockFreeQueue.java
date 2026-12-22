package com.msp.conc.msqueue;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Michael-Scott non-blocking CAS lock-free FIFO queue using a sentinel dummy head node.
 */
public final class MichaelScottLockFreeQueue<T> {

    private static final class Node<T> {
        volatile T item;
        final AtomicReference<Node<T>> next = new AtomicReference<>(null);

        Node(T item) {
            this.item = item;
        }
    }

    private final AtomicReference<Node<T>> head;
    private final AtomicReference<Node<T>> tail;
    private final AtomicInteger size = new AtomicInteger(0);

    public MichaelScottLockFreeQueue() {
        Node<T> dummy = new Node<>(null);
        this.head = new AtomicReference<>(dummy);
        this.tail = new AtomicReference<>(dummy);
    }

    public void enqueue(T item) {
        Objects.requireNonNull(item, "item cannot be null");
        Node<T> newNode = new Node<>(item);
        while (true) {
            Node<T> curTail = tail.get();
            Node<T> tailNext = curTail.next.get();
            if (curTail == tail.get()) {
                if (tailNext == null) {
                    if (curTail.next.compareAndSet(null, newNode)) {
                        tail.compareAndSet(curTail, newNode);
                        size.incrementAndGet();
                        return;
                    }
                } else {
                    tail.compareAndSet(curTail, tailNext);
                }
            }
        }
    }

    public Optional<T> dequeue() {
        while (true) {
            Node<T> curHead = head.get();
            Node<T> curTail = tail.get();
            Node<T> first = curHead.next.get();
            if (curHead == head.get()) {
                if (curHead == curTail) {
                    if (first == null) {
                        return Optional.empty();
                    }
                    tail.compareAndSet(curTail, first);
                } else {
                    T val = first.item;
                    if (head.compareAndSet(curHead, first)) {
                        first.item = null;
                        size.decrementAndGet();
                        return Optional.ofNullable(val);
                    }
                }
            }
        }
    }

    public Optional<T> peek() {
        Node<T> first = head.get().next.get();
        return first == null ? Optional.empty() : Optional.ofNullable(first.item);
    }

    public boolean isEmpty() {
        return head.get().next.get() == null;
    }

    public int size() {
        return Math.max(0, size.get());
    }
}
