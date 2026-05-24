package net.aigrama.travel.reimburse.dto.reimbursement;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record ApprovalRequest(
    @NotBlank @Pattern(regexp = "APPROVED|REJECTED") String decision,
    @Size(max = 2000) String comments
) {
}
