package net.aigrama.travel.reimburse.repositories;

public record VectorSimilarityMatch(
    long embeddingRecordId,
    String entityType,
    long entityId,
    String contentText,
    double distance
) {
}
