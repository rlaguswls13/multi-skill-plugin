package com.msp.msg.approval;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * Multi-stage approval workflow engine supporting sequential stages where each stage
 * requires {@code minApprovals} from its authorized approver set (supports 1-of-N, M-of-N, and unanimous).
 */
public final class ApprovalWorkflowChain {

    public enum WorkflowStatus { PENDING, APPROVED, REJECTED }

    public record Stage(String stageName, Set<String> approvers, int minApprovals) {
        public Stage {
            Objects.requireNonNull(stageName, "stageName");
            approvers = Set.copyOf(Objects.requireNonNull(approvers, "approvers"));
            if (minApprovals <= 0 || minApprovals > approvers.size()) {
                throw new IllegalArgumentException("Invalid minApprovals for stage " + stageName);
            }
        }
    }

    private final List<Stage> stages;
    private final List<Set<String>> stageApprovals;
    private int currentStageIndex;
    private WorkflowStatus status = WorkflowStatus.PENDING;
    private String rejectedBy;

    public ApprovalWorkflowChain(List<Stage> stages) {
        Objects.requireNonNull(stages, "stages");
        if (stages.isEmpty()) throw new IllegalArgumentException("At least one stage required");
        this.stages = List.copyOf(stages);
        this.stageApprovals = new ArrayList<>(stages.size());
        for (int i = 0; i < stages.size(); i++) stageApprovals.add(new LinkedHashSet<>());
    }

    public synchronized WorkflowStatus approve(String approver) {
        Objects.requireNonNull(approver, "approver");
        if (status != WorkflowStatus.PENDING) return status;
        Stage stage = stages.get(currentStageIndex);
        if (!stage.approvers().contains(approver)) {
            throw new SecurityException("Approver '" + approver + "' not authorized for stage " + stage.stageName());
        }
        Set<String> approved = stageApprovals.get(currentStageIndex);
        approved.add(approver);
        if (approved.size() >= stage.minApprovals()) {
            currentStageIndex++;
            if (currentStageIndex >= stages.size()) {
                status = WorkflowStatus.APPROVED;
            }
        }
        return status;
    }

    public synchronized WorkflowStatus reject(String approver) {
        Objects.requireNonNull(approver, "approver");
        if (status != WorkflowStatus.PENDING) return status;
        Stage stage = stages.get(currentStageIndex);
        if (!stage.approvers().contains(approver)) {
            throw new SecurityException("Approver '" + approver + "' not authorized for stage " + stage.stageName());
        }
        status = WorkflowStatus.REJECTED;
        rejectedBy = approver;
        return status;
    }

    public synchronized WorkflowStatus status() { return status; }
    public synchronized int currentStageIndex() { return currentStageIndex; }
    public synchronized String rejectedBy() { return rejectedBy; }
}
