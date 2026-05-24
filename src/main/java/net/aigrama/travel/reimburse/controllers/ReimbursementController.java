package net.aigrama.travel.reimburse.controllers;

import jakarta.validation.Valid;
import java.util.List;
import java.time.LocalDate;

import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ContentDisposition;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import net.aigrama.travel.reimburse.dto.reimbursement.ApprovalRequest;
import net.aigrama.travel.reimburse.dto.reimbursement.CreateReimbursementRequest;
import net.aigrama.travel.reimburse.dto.reimbursement.ReimbursementResponse;
import net.aigrama.travel.reimburse.dto.reimbursement.ReceiptUploadResponse;
import net.aigrama.travel.reimburse.dto.reimbursement.ReceiptSummaryResponse;
import net.aigrama.travel.reimburse.services.ReceiptService;
import net.aigrama.travel.reimburse.services.ReimbursementService;

@RestController
@RequestMapping("/api/reimbursements")
public class ReimbursementController {

    private final ReimbursementService reimbursementService;
    private final ReceiptService receiptService;

    public ReimbursementController(ReimbursementService reimbursementService, ReceiptService receiptService) {
        this.reimbursementService = reimbursementService;
        this.receiptService = receiptService;
    }

    @PostMapping
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<ReimbursementResponse> create(@Valid @RequestBody CreateReimbursementRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(reimbursementService.create(request));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<ReimbursementResponse> update(
        @PathVariable("id") long id,
        @Valid @RequestBody CreateReimbursementRequest request
    ) {
        return ResponseEntity.ok(reimbursementService.updateOwn(id, request));
    }

    @DeleteMapping("/{id}")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<Void> delete(@PathVariable("id") long id) {
        reimbursementService.deleteOwn(id);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/my")
    @PreAuthorize("hasRole('EMPLOYEE')")
    public ResponseEntity<List<ReimbursementResponse>> listForCurrentUser() {
        return ResponseEntity.ok(reimbursementService.listForCurrentUser());
    }

    @GetMapping("/uploadable")
    @PreAuthorize("hasAnyRole('EMPLOYEE','MANAGER','FINANCE_ADMIN','SYSTEM_ADMIN')")
    public ResponseEntity<List<ReimbursementResponse>> listUploadable() {
        return ResponseEntity.ok(reimbursementService.listForReceiptUpload());
    }

    @GetMapping("/manager/queue")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<List<ReimbursementResponse>> listForManagerQueue() {
        return ResponseEntity.ok(reimbursementService.listForManagerQueue());
    }

    @GetMapping("/finance/queue")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<List<ReimbursementResponse>> listForFinanceQueue() {
        return ResponseEntity.ok(reimbursementService.listForFinanceQueue());
    }

    @GetMapping("/{id}")
    @PreAuthorize("isAuthenticated()")
    public ResponseEntity<ReimbursementResponse> getById(@PathVariable("id") long id) {
        return ResponseEntity.ok(reimbursementService.getById(id));
    }

    @PostMapping("/{id}/approve")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<ReimbursementResponse> approve(
        @PathVariable("id") long id,
        @Valid @RequestBody ApprovalRequest request
    ) {
        return ResponseEntity.ok(reimbursementService.managerReview(id, request));
    }

    @PostMapping("/{id}/finance-validate")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<ReimbursementResponse> financeValidate(
        @PathVariable("id") long id,
        @Valid @RequestBody ApprovalRequest request
    ) {
        return ResponseEntity.ok(reimbursementService.financeValidate(id, request));
    }

    @PostMapping(value = "/{id}/receipts", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('EMPLOYEE','MANAGER','FINANCE_ADMIN','SYSTEM_ADMIN')")
    public ResponseEntity<ReceiptUploadResponse> uploadReceipts(
        @PathVariable("id") long id,
        @RequestParam("receiptDate") LocalDate receiptDate,
        @RequestPart("files") MultipartFile[] files
    ) {
        return ResponseEntity.status(HttpStatus.CREATED).body(receiptService.upload(id, receiptDate, files));
    }

    @GetMapping("/{id}/receipts")
    @PreAuthorize("hasAnyRole('EMPLOYEE','MANAGER','FINANCE_ADMIN','SYSTEM_ADMIN')")
    public ResponseEntity<List<ReceiptSummaryResponse>> listReceipts(@PathVariable("id") long id) {
        return ResponseEntity.ok(receiptService.listForReimbursement(id));
    }

    @PostMapping(value = "/{id}/receipts/{receiptId}", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @PreAuthorize("hasAnyRole('EMPLOYEE','MANAGER','FINANCE_ADMIN','SYSTEM_ADMIN')")
    public ResponseEntity<ReceiptSummaryResponse> updateReceipt(
        @PathVariable("id") long id,
        @PathVariable("receiptId") long receiptId,
        @RequestParam(value = "receiptDate", required = false) LocalDate receiptDate,
        @RequestPart(value = "file", required = false) MultipartFile file
    ) {
        return ResponseEntity.ok(receiptService.updateReceipt(id, receiptId, receiptDate, file));
    }

    @GetMapping(value = "/{id}/receipts/{receiptId}/content")
    @PreAuthorize("hasAnyRole('EMPLOYEE','MANAGER','FINANCE_ADMIN','SYSTEM_ADMIN')")
    public ResponseEntity<byte[]> getReceiptContent(
        @PathVariable("id") long id,
        @PathVariable("receiptId") long receiptId
    ) {
        ReceiptService.ReceiptContentResponse content = receiptService.getReceiptContent(id, receiptId);
        MediaType mediaType = MediaType.parseMediaType(content.contentType());
        HttpHeaders headers = new HttpHeaders();
        headers.setContentDisposition(ContentDisposition.inline().filename(content.fileName()).build());
        return ResponseEntity.ok()
            .headers(headers)
            .contentType(mediaType)
            .body(content.content());
    }
}
