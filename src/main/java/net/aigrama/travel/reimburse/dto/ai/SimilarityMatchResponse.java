package net.aigrama.travel.reimburse.dto.ai;

public record SimilarityMatchResponse(
    long embeddingRecordId,
    String entityType,
    long entityId,
    double distance,
    String contentPreview
) {
}
