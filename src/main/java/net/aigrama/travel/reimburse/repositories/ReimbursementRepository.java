package net.aigrama.travel.reimburse.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import net.aigrama.travel.reimburse.entities.Reimbursement;
import net.aigrama.travel.reimburse.entities.ReimbursementStatus;

public interface ReimbursementRepository extends JpaRepository<Reimbursement, Long> {

    List<Reimbursement> findByEmployeeIdOrderByCreatedAtDesc(Long employeeId);

    List<Reimbursement> findByStatusOrderByCreatedAtAsc(ReimbursementStatus status);

    List<Reimbursement> findByManagerIdAndStatusOrderByCreatedAtAsc(Long managerId, ReimbursementStatus status);

    List<Reimbursement> findByFinanceAdminIdAndStatusOrderByCreatedAtAsc(Long financeAdminId, ReimbursementStatus status);
}
