package com.msp.msg.dagworkflow;

import java.time.Duration;
import java.util.List;
import java.util.Map;

/**
 * Execution outcome types for {@link DagWorkflow}.
 */
public final class WorkflowResults {

    private WorkflowResults() {
    }

    public enum TaskStatus {
        SUCCEEDED,
        FAILED,
        SKIPPED
    }

    public record TaskResult(
            String taskId,
            TaskStatus status,
            Object output,
            Throwable error,
            Duration duration
    ) {
    }

    public record WorkflowResult(
            boolean success,
            List<List<String>> executionLevels,
            Map<String, TaskResult> taskResults,
            Duration totalDuration
    ) {
    }
}
