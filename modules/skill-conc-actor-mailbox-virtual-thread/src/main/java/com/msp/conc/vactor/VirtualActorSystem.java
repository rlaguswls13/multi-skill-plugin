package com.msp.conc.vactor;

import java.time.Duration;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

/**
 * Lightweight registry managing a collection of Virtual Thread {@link ActorMailbox} instances.
 */
public final class VirtualActorSystem implements AutoCloseable {

    private final ConcurrentHashMap<String, ActorMailbox<?>> actors = new ConcurrentHashMap<>();

    public <M> ActorMailbox<M> spawn(String name, int mailboxCapacity, ActorBehavior<M> behavior) {
        return spawn(ActorConfig.of(name, mailboxCapacity), behavior);
    }

    public <M> ActorMailbox<M> spawn(ActorConfig config, ActorBehavior<M> behavior) {
        Objects.requireNonNull(config, "config must not be null");
        Objects.requireNonNull(behavior, "behavior must not be null");
        ActorMailbox<M> mailbox = new ActorMailbox<>(config, behavior);
        ActorMailbox<?> existing = actors.putIfAbsent(config.name(), mailbox);
        if (existing != null) {
            mailbox.shutdownNow();
            throw new IllegalArgumentException("Actor already registered: " + config.name());
        }
        return mailbox;
    }

    public <M> ActorMailbox<M> spawnConsumer(String name, int mailboxCapacity, Consumer<M> consumer) {
        Objects.requireNonNull(consumer, "consumer must not be null");
        return spawn(name, mailboxCapacity, msg -> {
            consumer.accept(msg);
            return null;
        });
    }

    public Optional<ActorMailbox<?>> find(String name) {
        Objects.requireNonNull(name, "name must not be null");
        return Optional.ofNullable(actors.get(name));
    }

    public int actorCount() {
        return actors.size();
    }

    public boolean shutdownAll(Duration timeoutPerActor) throws InterruptedException {
        Objects.requireNonNull(timeoutPerActor, "timeoutPerActor must not be null");
        boolean allClean = true;
        for (ActorMailbox<?> actor : actors.values()) {
            if (!actor.shutdownGracefully(timeoutPerActor)) {
                actor.shutdownNow();
                allClean = false;
            }
        }
        actors.clear();
        return allClean;
    }

    @Override
    public void close() {
        try {
            shutdownAll(Duration.ofSeconds(5));
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            for (ActorMailbox<?> actor : actors.values()) {
                actor.shutdownNow();
            }
            actors.clear();
        }
    }
}
