package net.aigrama.travel.reimburse.dto.ai;

public record ExtractResponse(
    String extractedJson,
    String policyAssessment,
    boolean fallbackUsed
) {
}
