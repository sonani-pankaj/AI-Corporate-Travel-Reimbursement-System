package net.aigrama.travel.reimburse.dto.reimbursement;

import java.math.BigDecimal;
import java.time.LocalDate;

public record ReceiptSummaryResponse(
    long id,
    String originalFilename,
    String vendor,
    LocalDate receiptDate,
    BigDecimal totalAmount,
    String currency,
    String expenseCategory
) {
}
