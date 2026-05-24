package net.aigrama.travel.reimburse.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import net.aigrama.travel.reimburse.entities.PolicyDocument;

public interface PolicyDocumentRepository extends JpaRepository<PolicyDocument, Long> {

    List<PolicyDocument> findByActiveTrueOrderByCreatedAtDesc();
}
