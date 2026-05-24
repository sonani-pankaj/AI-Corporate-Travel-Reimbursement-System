package net.aigrama.travel.reimburse.dto.reimbursement;

import java.util.List;

public record ReceiptUploadResponse(
    long reimbursementId,
    int uploadedCount,
    List<ReceiptSummaryResponse> uploadedReceipts
) {
}
