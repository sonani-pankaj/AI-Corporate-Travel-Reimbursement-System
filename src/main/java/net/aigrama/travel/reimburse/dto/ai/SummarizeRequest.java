package net.aigrama.travel.reimburse.dto.ai;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SummarizeRequest(
    Long reimbursementId,
    @NotBlank @Size(max = 50000) String reimbursementDetails
) {
}
