package com.msp.cloud.di;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class LightweightDiContainerTest {

    record Repo(String dsn) {}
    record Service(Repo repo) {}

    @Test
    void resolvesSingletonGraphAndCachesInstance() {
        var di = new LightweightDiContainer()
                .registerInstance(String.class, "jdbc:h2:mem")
                .registerSingleton(Repo.class, c -> new Repo(c.resolve(String.class)))
                .registerSingleton(Service.class, c -> new Service(c.resolve(Repo.class)));

        Service s1 = di.resolve(Service.class);
        Service s2 = di.resolve(Service.class);
        assertSame(s1, s2);
        assertEquals("jdbc:h2:mem", s1.repo().dsn());
    }

    @Test
    void createsFreshInstancePerPrototypeResolve() {
        AtomicInteger seq = new AtomicInteger();
        var di = new LightweightDiContainer()
                .registerPrototype(Integer.class, c -> seq.incrementAndGet());
        assertEquals(1, di.resolve(Integer.class));
        assertEquals(2, di.resolve(Integer.class));
    }

    @Test
    void detectsCircularDependencies() {
        var di = new LightweightDiContainer()
                .registerSingleton(String.class, c -> c.resolve(Integer.class).toString())
                .registerSingleton(Integer.class, c -> c.resolve(String.class).length());
        assertThrows(IllegalStateException.class, () -> di.resolve(String.class));
    }
}
