package net.aigrama.travel.reimburse.dto.ai;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record FraudCheckRequest(
    @NotBlank String entityType,
    Long entityId,
    @NotBlank @Size(max = 50000) String contentText,
    @Min(1) @Max(20) Integer topK
) {
}
