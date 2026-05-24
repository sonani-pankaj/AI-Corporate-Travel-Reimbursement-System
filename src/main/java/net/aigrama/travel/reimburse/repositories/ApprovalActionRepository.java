package net.aigrama.travel.reimburse.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import net.aigrama.travel.reimburse.entities.ApprovalAction;
import net.aigrama.travel.reimburse.entities.ApprovalLevel;

public interface ApprovalActionRepository extends JpaRepository<ApprovalAction, Long> {

    List<ApprovalAction> findByReimbursementIdOrderByDecidedAtAsc(Long reimbursementId);

    List<ApprovalAction> findByReviewerIdAndApprovalLevelOrderByDecidedAtDesc(Long reviewerId, ApprovalLevel approvalLevel);
}
