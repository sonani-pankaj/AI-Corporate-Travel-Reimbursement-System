package net.aigrama.travel.reimburse.repositories;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import net.aigrama.travel.reimburse.entities.Receipt;

public interface ReceiptRepository extends JpaRepository<Receipt, Long> {

    List<Receipt> findByReimbursementIdOrderByCreatedAtAsc(Long reimbursementId);

    Optional<Receipt> findByIdAndReimbursementId(Long id, Long reimbursementId);

    boolean existsBySha256Hash(String sha256Hash);
}
