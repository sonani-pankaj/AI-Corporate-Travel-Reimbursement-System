package net.aigrama.travel.reimburse.repositories;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import net.aigrama.travel.reimburse.entities.EmbeddingEntityType;
import net.aigrama.travel.reimburse.entities.EmbeddingRecord;

public interface EmbeddingRecordRepository extends JpaRepository<EmbeddingRecord, Long> {

    List<EmbeddingRecord> findByEntityTypeAndEntityId(EmbeddingEntityType entityType, Long entityId);
}
