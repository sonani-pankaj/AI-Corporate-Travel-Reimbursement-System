package net.aigrama.travel.reimburse.controllers;

import jakarta.validation.Valid;

import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import net.aigrama.travel.reimburse.ai.services.AiWorkflowService;
import net.aigrama.travel.reimburse.dto.ai.ExtractRequest;
import net.aigrama.travel.reimburse.dto.ai.ExtractResponse;
import net.aigrama.travel.reimburse.dto.ai.FraudCheckRequest;
import net.aigrama.travel.reimburse.dto.ai.FraudCheckResponse;
import net.aigrama.travel.reimburse.dto.ai.SummarizeRequest;
import net.aigrama.travel.reimburse.dto.ai.SummarizeResponse;

@RestController
@RequestMapping("/api/ai")
public class AiController {

    private final AiWorkflowService aiWorkflowService;

    public AiController(AiWorkflowService aiWorkflowService) {
        this.aiWorkflowService = aiWorkflowService;
    }

    @PostMapping("/extract")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<ExtractResponse> extract(@Valid @RequestBody ExtractRequest request) {
        return ResponseEntity.ok(aiWorkflowService.extract(request));
    }

    @PostMapping("/summarize")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<SummarizeResponse> summarize(@Valid @RequestBody SummarizeRequest request) {
        return ResponseEntity.ok(aiWorkflowService.summarize(request));
    }

    @PostMapping("/fraud-check")
    @PreAuthorize("hasRole('SYSTEM_ADMIN')")
    public ResponseEntity<FraudCheckResponse> fraudCheck(@Valid @RequestBody FraudCheckRequest request) {
        return ResponseEntity.ok(aiWorkflowService.fraudCheck(request));
    }
}
