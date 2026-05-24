package net.aigrama.travel.reimburse.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ExtractRequest(
    Long reimbursementId,
    @NotBlank @Size(max = 50000) String receiptText
) {
}
