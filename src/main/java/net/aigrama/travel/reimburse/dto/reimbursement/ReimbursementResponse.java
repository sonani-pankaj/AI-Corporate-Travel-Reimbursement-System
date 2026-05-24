package net.aigrama.travel.reimburse.dto.reimbursement;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

public record ReimbursementResponse(
    long id,
    String title,
    String purpose,
    LocalDate tripStartDate,
    LocalDate tripEndDate,
    String currency,
    BigDecimal totalAmount,
    String status,
    Instant submittedAt,
    String employeeEmail,
    String managerEmail,
    String financeAdminEmail,
    List<ReceiptSummaryResponse> receipts,
    Instant createdAt,
    Instant updatedAt
) {
}
