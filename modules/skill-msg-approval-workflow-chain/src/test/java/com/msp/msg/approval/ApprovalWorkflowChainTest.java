package com.msp.msg.approval;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ApprovalWorkflowChainTest {

    @Test
    void advancesThroughQuorumStagesToFinalApproval() {
        var wf = new ApprovalWorkflowChain(List.of(
                new ApprovalWorkflowChain.Stage("team-lead", Set.of("lead1", "lead2"), 1),
                new ApprovalWorkflowChain.Stage("security", Set.of("sec1", "sec2"), 2)
        ));
        assertEquals(ApprovalWorkflowChain.WorkflowStatus.PENDING, wf.approve("lead1"));
        assertEquals(1, wf.currentStageIndex());
        assertEquals(ApprovalWorkflowChain.WorkflowStatus.PENDING, wf.approve("sec1"));
        assertEquals(ApprovalWorkflowChain.WorkflowStatus.APPROVED, wf.approve("sec2"));
    }

    @Test
    void haltsImmediatelyOnRejection() {
        var wf = new ApprovalWorkflowChain(List.of(
                new ApprovalWorkflowChain.Stage("finance", Set.of("cfo"), 1)));
        assertEquals(ApprovalWorkflowChain.WorkflowStatus.REJECTED, wf.reject("cfo"));
        assertEquals("cfo", wf.rejectedBy());
    }

    @Test
    void blocksUnauthorizedApprover() {
        var wf = new ApprovalWorkflowChain(List.of(
                new ApprovalWorkflowChain.Stage("ops", Set.of("alice"), 1)));
        assertThrows(SecurityException.class, () -> wf.approve("bob"));
    }
}
