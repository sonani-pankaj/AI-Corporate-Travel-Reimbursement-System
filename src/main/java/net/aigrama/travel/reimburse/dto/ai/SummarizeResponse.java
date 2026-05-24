package net.aigrama.travel.reimburse.dto.ai;

public record SummarizeResponse(
    String summary,
    boolean fallbackUsed
) {
}
