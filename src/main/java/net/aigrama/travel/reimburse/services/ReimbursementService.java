package net.aigrama.travel.reimburse.services;

import java.time.Instant;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.Set;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import net.aigrama.travel.reimburse.dto.reimbursement.ApprovalRequest;
import net.aigrama.travel.reimburse.dto.reimbursement.CreateReimbursementRequest;
import net.aigrama.travel.reimburse.dto.reimbursement.ExpenseDayEntryRequest;
import net.aigrama.travel.reimburse.dto.reimbursement.ReimbursementResponse;
import net.aigrama.travel.reimburse.dto.reimbursement.ReceiptSummaryResponse;
import net.aigrama.travel.reimburse.entities.ApprovalAction;
import net.aigrama.travel.reimburse.entities.ApprovalDecisionType;
import net.aigrama.travel.reimburse.entities.ApprovalLevel;
import net.aigrama.travel.reimburse.entities.AuditLog;
import net.aigrama.travel.reimburse.entities.Reimbursement;
import net.aigrama.travel.reimburse.entities.ReimbursementStatus;
import net.aigrama.travel.reimburse.entities.RoleName;
import net.aigrama.travel.reimburse.entities.User;
import net.aigrama.travel.reimburse.repositories.ApprovalActionRepository;
import net.aigrama.travel.reimburse.repositories.AuditLogRepository;
import net.aigrama.travel.reimburse.repositories.ReceiptRepository;
import net.aigrama.travel.reimburse.repositories.ReimbursementRepository;

@Service
public class ReimbursementService {

    private static final Set<ReimbursementStatus> EMPLOYEE_EDITABLE_STATUSES = Set.of(
        ReimbursementStatus.SUBMITTED,
        ReimbursementStatus.MANAGER_REJECTED,
        ReimbursementStatus.FINANCE_REJECTED
    );

    private final ReimbursementRepository reimbursementRepository;
    private final ReceiptRepository receiptRepository;
    private final ApprovalActionRepository approvalActionRepository;
    private final AuditLogRepository auditLogRepository;
    private final CurrentUserService currentUserService;

    public ReimbursementService(
        ReimbursementRepository reimbursementRepository,
        ReceiptRepository receiptRepository,
        ApprovalActionRepository approvalActionRepository,
        AuditLogRepository auditLogRepository,
        CurrentUserService currentUserService
    ) {
        this.reimbursementRepository = reimbursementRepository;
        this.receiptRepository = receiptRepository;
        this.approvalActionRepository = approvalActionRepository;
        this.auditLogRepository = auditLogRepository;
        this.currentUserService = currentUserService;
    }

    @Transactional
    public ReimbursementResponse create(CreateReimbursementRequest request) {
        User actor = currentUserService.getCurrentUser();
        ensureAnyRole(actor, RoleName.EMPLOYEE);

        if (request.tripEndDate().isBefore(request.tripStartDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Trip end date must be on or after trip start date");
        }

        List<ExpenseDayEntryRequest> dailyExpenses = request.dailyExpenses() == null ? List.of() : request.dailyExpenses();
        BigDecimal computedTotal = request.totalAmount();
        if (!dailyExpenses.isEmpty()) {
            computedTotal = BigDecimal.ZERO;
            for (ExpenseDayEntryRequest entry : dailyExpenses) {
                if (entry.expenseDate().isBefore(request.tripStartDate()) || entry.expenseDate().isAfter(request.tripEndDate())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Daily expense date must be within trip start and end dates");
                }
                computedTotal = computedTotal.add(entry.amount());
            }
        }

        Reimbursement reimbursement = new Reimbursement();
        reimbursement.setEmployee(actor);
        reimbursement.setTitle(request.title().trim());
        reimbursement.setPurpose(buildPurposeWithDailyExpenses(request.purpose(), dailyExpenses));
        reimbursement.setTripStartDate(request.tripStartDate());
        reimbursement.setTripEndDate(request.tripEndDate());
        reimbursement.setCurrency(request.currency().toUpperCase());
        reimbursement.setTotalAmount(computedTotal);
        reimbursement.setStatus(ReimbursementStatus.SUBMITTED);
        reimbursement.setSubmittedAt(Instant.now());

        Reimbursement saved = reimbursementRepository.save(reimbursement);

        writeAudit(actor, "REIMBURSEMENT_CREATED", "REIMBURSEMENT", saved.getId(),
            "Employee submitted reimbursement in SUBMITTED status");

        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public ReimbursementResponse getById(long reimbursementId) {
        User actor = currentUserService.getCurrentUser();
        Reimbursement reimbursement = getRequired(reimbursementId);

        ensureCanView(actor, reimbursement);

        return toResponse(reimbursement);
    }

    @Transactional(readOnly = true)
    public List<ReimbursementResponse> listForCurrentUser() {
        User actor = currentUserService.getCurrentUser();
        ensureAnyRole(actor, RoleName.EMPLOYEE);

        return reimbursementRepository.findByEmployeeIdOrderByCreatedAtDesc(actor.getId()).stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<ReimbursementResponse> listForReceiptUpload() {
        User actor = currentUserService.getCurrentUser();
        ensureAnyRole(actor, RoleName.EMPLOYEE, RoleName.MANAGER, RoleName.FINANCE_ADMIN, RoleName.SYSTEM_ADMIN);

        if (hasRole(actor, RoleName.EMPLOYEE)) {
            return reimbursementRepository.findByEmployeeIdOrderByCreatedAtDesc(actor.getId()).stream()
                .map(this::toResponse)
                .toList();
        }

        return reimbursementRepository.findAll().stream()
            .sorted(Comparator.comparing(Reimbursement::getCreatedAt).reversed())
            .map(this::toResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<ReimbursementResponse> listForManagerQueue() {
        User actor = currentUserService.getCurrentUser();
        ensureAnyRole(actor, RoleName.MANAGER, RoleName.SYSTEM_ADMIN);

        return reimbursementRepository.findByStatusOrderByCreatedAtAsc(ReimbursementStatus.SUBMITTED).stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional(readOnly = true)
    public List<ReimbursementResponse> listForFinanceQueue() {
        User actor = currentUserService.getCurrentUser();
        ensureAnyRole(actor, RoleName.FINANCE_ADMIN, RoleName.SYSTEM_ADMIN);

        return reimbursementRepository.findByStatusOrderByCreatedAtAsc(ReimbursementStatus.MANAGER_APPROVED).stream()
            .map(this::toResponse)
            .toList();
    }

    @Transactional
    public ReimbursementResponse updateOwn(long reimbursementId, CreateReimbursementRequest request) {
        User actor = currentUserService.getCurrentUser();
        ensureAnyRole(actor, RoleName.EMPLOYEE);

        Reimbursement reimbursement = getRequired(reimbursementId);
        ensureEmployeeOwnership(actor, reimbursement);
        ensureEditableByEmployee(reimbursement);

        applyRequestToReimbursement(reimbursement, request);
        reimbursement.setStatus(ReimbursementStatus.SUBMITTED);
        reimbursement.setSubmittedAt(Instant.now());
        reimbursement.setManager(null);
        reimbursement.setFinanceAdmin(null);

        Reimbursement saved = reimbursementRepository.save(reimbursement);
        writeAudit(actor, "REIMBURSEMENT_UPDATED", "REIMBURSEMENT", saved.getId(),
            "Employee updated reimbursement and resubmitted for review");

        return toResponse(saved);
    }

    @Transactional
    public void deleteOwn(long reimbursementId) {
        User actor = currentUserService.getCurrentUser();
        ensureAnyRole(actor, RoleName.EMPLOYEE);

        Reimbursement reimbursement = getRequired(reimbursementId);
        ensureEmployeeOwnership(actor, reimbursement);
        ensureEditableByEmployee(reimbursement);

        reimbursementRepository.delete(reimbursement);
        writeAudit(actor, "REIMBURSEMENT_DELETED", "REIMBURSEMENT", reimbursementId,
            "Employee deleted reimbursement before final approval");
    }

    @Transactional
    public ReimbursementResponse managerReview(long reimbursementId, ApprovalRequest request) {
        User actor = currentUserService.getCurrentUser();
        ensureAnyRole(actor, RoleName.MANAGER, RoleName.SYSTEM_ADMIN);

        Reimbursement reimbursement = getRequired(reimbursementId);

        if (reimbursement.getStatus() != ReimbursementStatus.SUBMITTED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Only SUBMITTED reimbursements can be reviewed by managers");
        }

        ApprovalDecisionType decision = ApprovalDecisionType.valueOf(request.decision());

        if (reimbursement.getManager() == null) {
            reimbursement.setManager(actor);
        }

        if (decision == ApprovalDecisionType.APPROVED) {
            reimbursement.setStatus(ReimbursementStatus.MANAGER_APPROVED);
        } else {
            reimbursement.setStatus(ReimbursementStatus.MANAGER_REJECTED);
        }

        ApprovalAction action = new ApprovalAction();
        action.setReimbursement(reimbursement);
        action.setReviewer(actor);
        action.setApprovalLevel(ApprovalLevel.MANAGER);
        action.setDecisionType(decision);
        action.setComments(request.comments());
        action.setDecidedAt(Instant.now());
        approvalActionRepository.save(action);

        Reimbursement saved = reimbursementRepository.save(reimbursement);

        writeAudit(actor, "MANAGER_REVIEWED_REIMBURSEMENT", "REIMBURSEMENT", saved.getId(),
            "Manager decision=" + decision.name());

        return toResponse(saved);
    }

    @Transactional
    public ReimbursementResponse financeValidate(long reimbursementId, ApprovalRequest request) {
        User actor = currentUserService.getCurrentUser();
        ensureAnyRole(actor, RoleName.FINANCE_ADMIN, RoleName.SYSTEM_ADMIN);

        Reimbursement reimbursement = getRequired(reimbursementId);

        if (reimbursement.getStatus() != ReimbursementStatus.MANAGER_APPROVED) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Only MANAGER_APPROVED reimbursements can be validated by finance");
        }

        ApprovalDecisionType decision = ApprovalDecisionType.valueOf(request.decision());

        reimbursement.setFinanceAdmin(actor);

        if (decision == ApprovalDecisionType.APPROVED) {
            reimbursement.setStatus(ReimbursementStatus.FINANCE_VALIDATED);
        } else {
            reimbursement.setStatus(ReimbursementStatus.FINANCE_REJECTED);
        }

        ApprovalAction action = new ApprovalAction();
        action.setReimbursement(reimbursement);
        action.setReviewer(actor);
        action.setApprovalLevel(ApprovalLevel.FINANCE);
        action.setDecisionType(decision);
        action.setComments(request.comments());
        action.setDecidedAt(Instant.now());
        approvalActionRepository.save(action);

        Reimbursement saved = reimbursementRepository.save(reimbursement);

        writeAudit(actor, "FINANCE_VALIDATED_REIMBURSEMENT", "REIMBURSEMENT", saved.getId(),
            "Finance decision=" + decision.name());

        return toResponse(saved);
    }

    private Reimbursement getRequired(long reimbursementId) {
        return reimbursementRepository.findById(reimbursementId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reimbursement not found"));
    }

    private void ensureEmployeeOwnership(User actor, Reimbursement reimbursement) {
        if (!reimbursement.getEmployee().getId().equals(actor.getId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Employees can only manage their own reimbursements");
        }
    }

    private void ensureEditableByEmployee(Reimbursement reimbursement) {
        if (!EMPLOYEE_EDITABLE_STATUSES.contains(reimbursement.getStatus())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Only SUBMITTED or REJECTED reimbursements can be edited/deleted by employees");
        }
    }

    private void applyRequestToReimbursement(Reimbursement reimbursement, CreateReimbursementRequest request) {
        if (request.tripEndDate().isBefore(request.tripStartDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Trip end date must be on or after trip start date");
        }

        List<ExpenseDayEntryRequest> dailyExpenses = request.dailyExpenses() == null ? List.of() : request.dailyExpenses();
        BigDecimal computedTotal = request.totalAmount();
        if (!dailyExpenses.isEmpty()) {
            computedTotal = BigDecimal.ZERO;
            for (ExpenseDayEntryRequest entry : dailyExpenses) {
                if (entry.expenseDate().isBefore(request.tripStartDate()) || entry.expenseDate().isAfter(request.tripEndDate())) {
                    throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                        "Daily expense date must be within trip start and end dates");
                }
                computedTotal = computedTotal.add(entry.amount());
            }
            reimbursement.setPurpose(buildPurposeWithDailyExpenses(request.purpose(), dailyExpenses));
        } else {
            reimbursement.setPurpose(request.purpose().trim());
        }

        reimbursement.setTitle(request.title().trim());
        reimbursement.setTripStartDate(request.tripStartDate());
        reimbursement.setTripEndDate(request.tripEndDate());
        reimbursement.setCurrency(request.currency().toUpperCase());
        reimbursement.setTotalAmount(computedTotal);
    }

    private void ensureCanView(User actor, Reimbursement reimbursement) {
        if (hasRole(actor, RoleName.SYSTEM_ADMIN) || hasRole(actor, RoleName.FINANCE_ADMIN)) {
            return;
        }

        if (hasRole(actor, RoleName.MANAGER)) {
            User manager = reimbursement.getManager();
            if (manager == null || !manager.getId().equals(actor.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Managers can only view reimbursements assigned to them");
            }
            return;
        }

        if (hasRole(actor, RoleName.EMPLOYEE)) {
            if (!reimbursement.getEmployee().getId().equals(actor.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Employees can only view their own reimbursements");
            }
            return;
        }

        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You are not allowed to view this reimbursement");
    }

    private void ensureAnyRole(User actor, RoleName... allowedRoles) {
        for (RoleName role : allowedRoles) {
            if (hasRole(actor, role)) {
                return;
            }
        }

        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission for this action");
    }

    private boolean hasRole(User actor, RoleName role) {
        return actor.getRoles().contains(role);
    }

    private void writeAudit(User actor, String action, String targetType, Long targetId, String details) {
        AuditLog log = new AuditLog();
        log.setActor(actor);
        log.setAction(action);
        log.setTargetType(targetType);
        log.setTargetId(targetId);
        log.setDetails(details);
        auditLogRepository.save(log);
    }

    private String buildPurposeWithDailyExpenses(String purpose, List<ExpenseDayEntryRequest> dailyExpenses) {
        String basePurpose = purpose == null ? "" : purpose.trim();
        if (dailyExpenses == null || dailyExpenses.isEmpty()) {
            return basePurpose;
        }

        StringBuilder builder = new StringBuilder();
        builder.append(basePurpose);
        builder.append("\n\nDaily Expense Breakdown:\n");

        for (ExpenseDayEntryRequest entry : dailyExpenses) {
            builder
                .append("- ")
                .append(entry.expenseDate())
                .append(" | ")
                .append(entry.category().trim())
                .append(" | ")
                .append(entry.amount())
                .append(" | Notes: ")
                .append(entry.notes() == null ? "" : entry.notes().trim())
                .append(" | Receipt: ")
                .append(entry.receiptReference() == null ? "" : entry.receiptReference().trim())
                .append("\n");
        }

        return builder.toString();
    }

    private ReimbursementResponse toResponse(Reimbursement reimbursement) {
        List<ReceiptSummaryResponse> receipts = receiptRepository.findByReimbursementIdOrderByCreatedAtAsc(reimbursement.getId())
            .stream()
            .map(receipt -> new ReceiptSummaryResponse(
                receipt.getId(),
                receipt.getOriginalFilename(),
                receipt.getVendor(),
                receipt.getReceiptDate(),
                receipt.getTotalAmount(),
                receipt.getCurrency(),
                receipt.getExpenseCategory()
            ))
            .toList();

        return new ReimbursementResponse(
            reimbursement.getId(),
            reimbursement.getTitle(),
            reimbursement.getPurpose(),
            reimbursement.getTripStartDate(),
            reimbursement.getTripEndDate(),
            reimbursement.getCurrency(),
            reimbursement.getTotalAmount(),
            reimbursement.getStatus().name(),
            reimbursement.getSubmittedAt(),
            reimbursement.getEmployee().getEmail(),
            reimbursement.getManager() == null ? null : reimbursement.getManager().getEmail(),
            reimbursement.getFinanceAdmin() == null ? null : reimbursement.getFinanceAdmin().getEmail(),
            receipts,
            reimbursement.getCreatedAt(),
            reimbursement.getUpdatedAt()
        );
    }
}
