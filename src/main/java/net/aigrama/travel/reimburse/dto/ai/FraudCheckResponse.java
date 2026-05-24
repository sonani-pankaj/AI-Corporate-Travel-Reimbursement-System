package net.aigrama.travel.reimburse.dto.ai;

import java.util.List;

public record FraudCheckResponse(
    double maxSimilarity,
    boolean flagged,
    String reason,
    String llmAssessment,
    boolean fallbackUsed,
    List<SimilarityMatchResponse> matches
) {
}
