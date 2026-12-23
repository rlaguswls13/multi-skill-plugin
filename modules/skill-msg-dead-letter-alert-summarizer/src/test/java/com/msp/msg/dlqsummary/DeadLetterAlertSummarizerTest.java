package com.msp.msg.dlqsummary;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DeadLetterAlertSummarizerTest {

    @Test
    void groupsByTopicAndErrorTypeSortedByCount() {
        var items = List.of(
                new DeadLetterAlertSummarizer.DlqItem("orders", "Timeout", "t1"),
                new DeadLetterAlertSummarizer.DlqItem("orders", "Timeout", "t2"),
                new DeadLetterAlertSummarizer.DlqItem("billing", "Schema", "s1"));
        var summary = DeadLetterAlertSummarizer.summarize(items, 5);
        assertEquals(3L, summary.totalItems());
        assertEquals("orders", summary.topGroups().get(0).topic());
        assertEquals(2L, summary.topGroups().get(0).count());
    }

    @Test
    void rendersMarkdownAlert() {
        var summary = DeadLetterAlertSummarizer.summarize(
                List.of(new DeadLetterAlertSummarizer.DlqItem("pay", "IO", "reset")), 3);
        assertTrue(summary.toMarkdown().contains("total=1"));
        assertTrue(summary.toMarkdown().contains("`pay`"));
    }

    @Test
    void handlesEmptyInput() {
        var s = DeadLetterAlertSummarizer.summarize(List.of(), 3);
        assertEquals(0L, s.totalItems());
        assertTrue(s.topGroups().isEmpty());
    }
}
