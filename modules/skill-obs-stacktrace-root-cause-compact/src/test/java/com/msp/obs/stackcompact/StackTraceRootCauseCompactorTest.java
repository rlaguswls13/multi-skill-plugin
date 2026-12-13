package com.msp.obs.stackcompact;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class StackTraceRootCauseCompactorTest {

    @Test
    void shouldExtractRootCauseFirstAndCollapseConsecutiveFrameworkFrames() {
        IllegalStateException root = new IllegalStateException("Connection pool exhausted");
        root.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("com.acme.db.OrderRepo", "save", "OrderRepo.java", 42),
                new StackTraceElement("org.springframework.jdbc.core.JdbcTemplate", "execute", "JdbcTemplate.java", 380),
                new StackTraceElement("org.springframework.aop.framework.ReflectiveMethodInvocation", "proceed", "ReflectiveMethodInvocation.java", 184),
                new StackTraceElement("io.netty.channel.AbstractChannelHandlerContext", "invokeChannelRead", "AbstractChannelHandlerContext.java", 444),
                new StackTraceElement("com.acme.service.OrderService", "placeOrder", "OrderService.java", 27),
                new StackTraceElement("java.base/java.lang.Thread", "run", "Thread.java", 1583),
                new StackTraceElement("java.lang.Thread", "run", "Thread.java", 1583)
        });

        RuntimeException outer = new RuntimeException("Checkout failed", root);
        outer.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("com.acme.web.OrderController", "create", "OrderController.java", 55),
                new StackTraceElement("org.apache.catalina.core.ApplicationFilterChain", "doFilter", "ApplicationFilterChain.java", 166)
        });

        CompactedStackTrace result = StackTraceRootCauseCompactor.compact(outer);
        assertEquals("java.lang.IllegalStateException", result.rootCause().exceptionClass());
        assertEquals("Connection pool exhausted", result.rootCause().message());
        assertEquals(2, result.causeChain().size());
        assertEquals("java.lang.IllegalStateException", result.causeChain().get(0).exceptionClass());
        assertEquals("java.lang.RuntimeException", result.causeChain().get(1).exceptionClass());

        String multi = result.toMultiLine();
        assertTrue(multi.startsWith("Root cause: java.lang.IllegalStateException: Connection pool exhausted"));
        assertTrue(multi.contains("at com.acme.db.OrderRepo.save(OrderRepo.java:42)"));
        assertTrue(multi.contains("[... 3 framework frames omitted]"));
        assertTrue(multi.contains("at com.acme.service.OrderService.placeOrder(OrderService.java:27)"));
        assertTrue(multi.contains("Wrapped by: java.lang.RuntimeException: Checkout failed"));
        assertTrue(multi.contains("[... 1 framework frame omitted]"));
    }

    @Test
    void shouldProduceCompactSingleLineSummaryForLogAggregators() {
        IllegalArgumentException root = new IllegalArgumentException("bad token");
        root.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("com.acme.auth.JwtParser", "verify", "JwtParser.java", 91),
                new StackTraceElement("sun.reflect.NativeMethodAccessorImpl", "invoke", "NativeMethodAccessorImpl.java", 62)
        });
        RuntimeException wrapper = new RuntimeException("Auth filter error", root);
        wrapper.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("com.acme.auth.AuthFilter", "filter", "AuthFilter.java", 33)
        });

        String single = StackTraceRootCauseCompactor.formatSingleLine(wrapper);
        assertFalse(single.contains("\n"));
        assertEquals(
                "RootCause: java.lang.IllegalArgumentException: bad token @ com.acme.auth.JwtParser.verify(JwtParser.java:91) [omitted=1]"
                        + " | WrappedBy: java.lang.RuntimeException: Auth filter error @ com.acme.auth.AuthFilter.filter(AuthFilter.java:33)",
                single);
    }

    @Test
    void shouldTruncateExcessiveApplicationFramesPerCause() {
        RuntimeException ex = new RuntimeException("deep recursion");
        ex.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("com.acme.App", "f1", "App.java", 1),
                new StackTraceElement("com.acme.App", "f2", "App.java", 2),
                new StackTraceElement("com.acme.App", "f3", "App.java", 3),
                new StackTraceElement("com.acme.App", "f4", "App.java", 4)
        });

        CompactStackConfig config = CompactStackConfig.builder().maxAppFramesPerCause(2).build();
        CompactedStackTrace compacted = StackTraceRootCauseCompactor.compact(ex, config);

        assertEquals(2, compacted.rootCause().appFrames().size());
        assertEquals(2, compacted.rootCause().truncatedAppFrames());
        assertTrue(compacted.toMultiLine().contains("[... 2 additional app frames truncated]"));
    }

    @Test
    void shouldHandleSingleExceptionWithoutCauseAndNullMessage() {
        NullPointerException npe = new NullPointerException();
        npe.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("com.acme.Calc", "sum", "Calc.java", 12)
        });

        String multi = StackTraceRootCauseCompactor.formatMultiLine(npe);
        assertTrue(multi.startsWith("java.lang.NullPointerException\n\tat com.acme.Calc.sum(Calc.java:12)"));
    }

    @Test
    void shouldRespectCustomPrefixesAndOuterFirstOrdering() {
        IllegalStateException root = new IllegalStateException("root");
        root.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("com.vendor.internal.Proxy", "call", "Proxy.java", 10),
                new StackTraceElement("com.acme.Core", "run", "Core.java", 20)
        });
        RuntimeException outer = new RuntimeException("outer", root);
        outer.setStackTrace(new StackTraceElement[]{
                new StackTraceElement("com.acme.Api", "handle", "Api.java", 5)
        });

        CompactStackConfig config = CompactStackConfig.builder()
                .collapsedPrefixes(Set.of("com.vendor.internal."))
                .rootCauseFirst(false)
                .includeLineNumbers(false)
                .build();

        CompactedStackTrace compacted = StackTraceRootCauseCompactor.compact(outer, config);
        assertEquals("java.lang.RuntimeException", compacted.causeChain().get(0).exceptionClass());
        assertEquals("java.lang.IllegalStateException", compacted.causeChain().get(1).exceptionClass());
        assertTrue(compacted.toMultiLine().contains("Caused by: java.lang.IllegalStateException: root"));
        assertTrue(compacted.toMultiLine().contains("at com.acme.Core.run"));
        assertFalse(compacted.toMultiLine().contains("Core.java:20"));
    }

    @Test
    void shouldGuardAgainstMaxDepthAndRejectNullInputs() {
        assertThrows(NullPointerException.class, () -> StackTraceRootCauseCompactor.compact(null));
        assertThrows(IllegalArgumentException.class, () -> CompactStackConfig.builder().maxAppFramesPerCause(0));
        assertThrows(IllegalArgumentException.class, () -> CompactStackConfig.builder().maxCauseDepth(0));

        RuntimeException e3 = new RuntimeException("level3");
        RuntimeException e2 = new RuntimeException("level2", e3);
        RuntimeException e1 = new RuntimeException("level1", e2);

        CompactStackConfig limited = CompactStackConfig.builder().maxCauseDepth(2).build();
        CompactedStackTrace result = StackTraceRootCauseCompactor.compact(e1, limited);
        assertEquals(2, result.causeChain().size());
        assertEquals("level2", result.rootCause().message());
    }
}
