package net.aigrama.travel.reimburse.dto.reimbursement;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateReimbursementRequest(
    @NotBlank @Size(max = 180) String title,
    @NotBlank @Size(max = 5000) String purpose,
    @NotNull LocalDate tripStartDate,
    @NotNull LocalDate tripEndDate,
    @NotBlank @Size(min = 3, max = 3) String currency,
    @NotNull @DecimalMin(value = "0.01") BigDecimal totalAmount,
    @Valid List<ExpenseDayEntryRequest> dailyExpenses
) {
}
