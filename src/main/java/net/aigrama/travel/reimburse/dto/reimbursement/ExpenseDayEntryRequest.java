package net.aigrama.travel.reimburse.dto.reimbursement;

import java.math.BigDecimal;
import java.time.LocalDate;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record ExpenseDayEntryRequest(
    @NotNull LocalDate expenseDate,
    @NotBlank @Size(max = 80) String category,
    @NotNull @DecimalMin(value = "0.01") BigDecimal amount,
    @Size(max = 500) String notes,
    @Size(max = 180) String receiptReference
) {
}