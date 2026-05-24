package net.aigrama.travel.reimburse.services;

import java.io.IOException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.file.Paths;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.LocalDate;
import java.util.HexFormat;
import java.util.List;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import net.aigrama.travel.reimburse.dto.reimbursement.ReceiptSummaryResponse;
import net.aigrama.travel.reimburse.dto.reimbursement.ReceiptUploadResponse;
import net.aigrama.travel.reimburse.entities.AuditLog;
import net.aigrama.travel.reimburse.entities.Receipt;
import net.aigrama.travel.reimburse.entities.Reimbursement;
import net.aigrama.travel.reimburse.entities.RoleName;
import net.aigrama.travel.reimburse.entities.User;
import net.aigrama.travel.reimburse.repositories.AuditLogRepository;
import net.aigrama.travel.reimburse.repositories.ReceiptRepository;
import net.aigrama.travel.reimburse.repositories.ReimbursementRepository;

@Service
public class ReceiptService {

    private final ReceiptRepository receiptRepository;
    private final ReimbursementRepository reimbursementRepository;
    private final AuditLogRepository auditLogRepository;
    private final CurrentUserService currentUserService;
    private final String receiptsDir;

    public ReceiptService(
        ReceiptRepository receiptRepository,
        ReimbursementRepository reimbursementRepository,
        AuditLogRepository auditLogRepository,
        CurrentUserService currentUserService,
        @Value("${app.storage.receipts-dir:uploads/receipts}") String receiptsDir
    ) {
        this.receiptRepository = receiptRepository;
        this.reimbursementRepository = reimbursementRepository;
        this.auditLogRepository = auditLogRepository;
        this.currentUserService = currentUserService;
        this.receiptsDir = receiptsDir;
    }

    @Transactional
    public ReceiptUploadResponse upload(long reimbursementId, LocalDate receiptDate, MultipartFile[] files) {
        if (files == null || files.length == 0) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "At least one file is required");
        }
        if (receiptDate == null) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Receipt date is required");
        }

        User actor = currentUserService.getCurrentUser();
        Reimbursement reimbursement = reimbursementRepository.findById(reimbursementId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reimbursement not found"));

        ensureCanManageReceipts(actor, reimbursement, false);

        if (receiptDate.isBefore(reimbursement.getTripStartDate())
            || receiptDate.isAfter(reimbursement.getTripEndDate())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Receipt date must be within trip start and end dates");
        }

        List<ReceiptSummaryResponse> uploaded = java.util.Arrays.stream(files)
            .filter(file -> file != null && !file.isEmpty())
            .map(file -> storeOne(file, reimbursement, actor, receiptDate))
            .toList();

        if (uploaded.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "All files were empty");
        }

        AuditLog auditLog = new AuditLog();
        auditLog.setActor(actor);
        auditLog.setAction("RECEIPTS_UPLOADED");
        auditLog.setTargetType("REIMBURSEMENT");
        auditLog.setTargetId(reimbursementId);
        auditLog.setDetails("Uploaded receipt count=" + uploaded.size());
        auditLogRepository.save(auditLog);

        return new ReceiptUploadResponse(reimbursementId, uploaded.size(), uploaded);
    }

    @Transactional(readOnly = true)
    public List<ReceiptSummaryResponse> listForReimbursement(long reimbursementId) {
        User actor = currentUserService.getCurrentUser();
        Reimbursement reimbursement = reimbursementRepository.findById(reimbursementId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reimbursement not found"));

        ensureCanManageReceipts(actor, reimbursement, false);

        return receiptRepository.findByReimbursementIdOrderByCreatedAtAsc(reimbursementId)
            .stream()
            .map(this::toSummary)
            .toList();
    }

    @Transactional
    public ReceiptSummaryResponse updateReceipt(long reimbursementId, long receiptId, LocalDate receiptDate, MultipartFile file) {
        User actor = currentUserService.getCurrentUser();
        Reimbursement reimbursement = reimbursementRepository.findById(reimbursementId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reimbursement not found"));

        ensureCanManageReceipts(actor, reimbursement, true);

        Receipt receipt = receiptRepository.findByIdAndReimbursementId(receiptId, reimbursementId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Receipt not found"));

        if (receiptDate != null) {
            if (receiptDate.isBefore(reimbursement.getTripStartDate()) || receiptDate.isAfter(reimbursement.getTripEndDate())) {
                throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                    "Receipt date must be within trip start and end dates");
            }
            receipt.setReceiptDate(receiptDate);
        }

        if (file != null && !file.isEmpty()) {
            replaceStoredFile(receipt, file);
        }

        Receipt saved = receiptRepository.save(receipt);

        AuditLog auditLog = new AuditLog();
        auditLog.setActor(actor);
        auditLog.setAction("RECEIPT_UPDATED");
        auditLog.setTargetType("RECEIPT");
        auditLog.setTargetId(saved.getId());
        auditLog.setDetails("Receipt updated for reimbursement=" + reimbursementId);
        auditLogRepository.save(auditLog);

        return toSummary(saved);
    }

    @Transactional(readOnly = true)
    public ReceiptContentResponse getReceiptContent(long reimbursementId, long receiptId) {
        User actor = currentUserService.getCurrentUser();
        Reimbursement reimbursement = reimbursementRepository.findById(reimbursementId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Reimbursement not found"));

        ensureCanManageReceipts(actor, reimbursement, false);

        Receipt receipt = receiptRepository.findByIdAndReimbursementId(receiptId, reimbursementId)
            .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Receipt not found"));

        byte[] bytes = receipt.getContentData();
        if (bytes == null || bytes.length == 0) {
            bytes = readLegacyFileContent(receipt);
        }

        return new ReceiptContentResponse(
            receipt.getOriginalFilename(),
            defaultContentType(receipt.getContentType()),
            bytes
        );
    }

    private ReceiptSummaryResponse storeOne(
        MultipartFile file,
        Reimbursement reimbursement,
        User actor,
        LocalDate receiptDate
    ) {
        String originalFilename = safeFileName(file.getOriginalFilename());
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Unable to read file: " + originalFilename, ex);
        }

        String sha256Hash = sha256(bytes);
        if (receiptRepository.existsBySha256Hash(sha256Hash)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Duplicate receipt detected: " + originalFilename);
        }

        Receipt receipt = new Receipt();
        receipt.setReimbursement(reimbursement);
        receipt.setOriginalFilename(originalFilename);
        receipt.setStoragePath("DB_BLOB");
        receipt.setContentType(defaultContentType(file.getContentType()));
        receipt.setSha256Hash(sha256Hash);
        receipt.setFileSizeBytes(file.getSize());
        receipt.setReceiptDate(receiptDate);
        receipt.setContentData(bytes);
        receipt.setUploadedBy(actor);

        Receipt saved = receiptRepository.save(receipt);

        return toSummary(saved);
    }

    private void replaceStoredFile(Receipt receipt, MultipartFile file) {
        String originalFilename = safeFileName(file.getOriginalFilename());
        byte[] bytes;
        try {
            bytes = file.getBytes();
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
                "Unable to read file: " + originalFilename, ex);
        }

        String sha256Hash = sha256(bytes);
        if (!sha256Hash.equals(receipt.getSha256Hash()) && receiptRepository.existsBySha256Hash(sha256Hash)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                "Duplicate receipt detected: " + originalFilename);
        }

        receipt.setOriginalFilename(originalFilename);
        receipt.setStoragePath("DB_BLOB");
        receipt.setContentType(defaultContentType(file.getContentType()));
        receipt.setFileSizeBytes(file.getSize());
        receipt.setSha256Hash(sha256Hash);
        receipt.setContentData(bytes);
    }

    private byte[] readLegacyFileContent(Receipt receipt) {
        if (receipt.getStoragePath() == null || receipt.getStoragePath().isBlank() || "DB_BLOB".equals(receipt.getStoragePath())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Receipt content is unavailable");
        }

        try {
            return java.nio.file.Files.readAllBytes(Paths.get(receipt.getStoragePath()));
        } catch (IOException ex) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Receipt file is missing", ex);
        }
    }

    private ReceiptSummaryResponse toSummary(Receipt receipt) {
        return new ReceiptSummaryResponse(
            receipt.getId(),
            receipt.getOriginalFilename(),
            receipt.getVendor(),
            receipt.getReceiptDate(),
            receipt.getTotalAmount() == null ? null : receipt.getTotalAmount().setScale(2, RoundingMode.HALF_UP),
            receipt.getCurrency(),
            receipt.getExpenseCategory()
        );
    }

    private void ensureCanManageReceipts(User actor, Reimbursement reimbursement, boolean employeeOnlyEdit) {
        if (hasRole(actor, RoleName.SYSTEM_ADMIN)) {
            return;
        }

        if (hasRole(actor, RoleName.EMPLOYEE)) {
            if (!reimbursement.getEmployee().getId().equals(actor.getId())) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "You can only access receipts for your own reimbursement");
            }
            return;
        }

        if (employeeOnlyEdit) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                "Only employee owner can edit uploaded receipts");
        }

        if (hasRole(actor, RoleName.MANAGER) || hasRole(actor, RoleName.FINANCE_ADMIN)) {
            return;
        }

        throw new ResponseStatusException(HttpStatus.FORBIDDEN, "You do not have permission for receipt operations");
    }

    private String defaultContentType(String contentType) {
        if (contentType == null || contentType.isBlank()) {
            return "application/octet-stream";
        }
        return contentType;
    }

    private boolean hasRole(User user, RoleName role) {
        return user.getRoles().contains(role);
    }

    private String safeFileName(String fileName) {
        if (fileName == null || fileName.isBlank()) {
            return "receipt.bin";
        }
        return fileName.replaceAll("[^a-zA-Z0-9._-]", "_");
    }

    private String sha256(byte[] input) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(input));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException("SHA-256 is not available", ex);
        }
    }

    public record ReceiptContentResponse(String fileName, String contentType, byte[] content) {
    }
}
