package net.aigrama.travel.reimburse.ai.services;

import java.util.ArrayList;
import java.util.List;

import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import net.aigrama.travel.reimburse.dto.ai.ExtractRequest;
import net.aigrama.travel.reimburse.dto.ai.ExtractResponse;
import net.aigrama.travel.reimburse.dto.ai.FraudCheckRequest;
import net.aigrama.travel.reimburse.dto.ai.FraudCheckResponse;
import net.aigrama.travel.reimburse.dto.ai.SimilarityMatchResponse;
import net.aigrama.travel.reimburse.dto.ai.SummarizeRequest;
import net.aigrama.travel.reimburse.dto.ai.SummarizeResponse;
import net.aigrama.travel.reimburse.entities.EmbeddingEntityType;
import net.aigrama.travel.reimburse.repositories.EmbeddingVectorJdbcRepository;
import net.aigrama.travel.reimburse.repositories.PolicyDocumentRepository;
import net.aigrama.travel.reimburse.repositories.VectorSimilarityMatch;

@Service
public class AiWorkflowService {

    private final ChatModel chatModel;
    private final EmbeddingModel embeddingModel;
    private final PromptTemplateService promptTemplateService;
    private final EmbeddingVectorJdbcRepository embeddingVectorJdbcRepository;
    private final PolicyDocumentRepository policyDocumentRepository;

    @Value("${app.ai.fraud.similarity-threshold:0.83}")
    private double similarityThreshold;

    public AiWorkflowService(
        ChatModel chatModel,
        EmbeddingModel embeddingModel,
        PromptTemplateService promptTemplateService,
        EmbeddingVectorJdbcRepository embeddingVectorJdbcRepository,
        PolicyDocumentRepository policyDocumentRepository
    ) {
        this.chatModel = chatModel;
        this.embeddingModel = embeddingModel;
        this.promptTemplateService = promptTemplateService;
        this.embeddingVectorJdbcRepository = embeddingVectorJdbcRepository;
        this.policyDocumentRepository = policyDocumentRepository;
    }

    public ExtractResponse extract(ExtractRequest request) {
        String extractTemplate = promptTemplateService.loadTemplate("receipt_extraction_prompt.txt");
        String policyText = policyDocumentRepository.findByActiveTrueOrderByCreatedAtDesc().stream()
            .limit(3)
            .map(doc -> doc.getTitle() + " v" + doc.getVersion() + ": " + doc.getDocumentText())
            .reduce((a, b) -> a + "\n\n" + b)
            .orElse("No policy documents available.");

        String extractionPrompt = extractTemplate
            + "\n\nReceipt text:\n" + request.receiptText()
            + "\n\nReturn strict JSON.";

        String policyPrompt = "Assess policy compliance for this extracted receipt information. "
            + "Use these policies:\n" + policyText
            + "\n\nExtracted data:\n" + request.receiptText();

        AiCallResult extraction = callModel(extractionPrompt,
            "{\"vendor\":null,\"receiptDate\":null,\"currency\":null,\"totalAmount\":null,\"category\":null,\"confidence\":0.0}");
        AiCallResult policy = callModel(policyPrompt, "Policy check unavailable. Manual review required.");

        return new ExtractResponse(extraction.content(), policy.content(), extraction.fallbackUsed() || policy.fallbackUsed());
    }

    public SummarizeResponse summarize(SummarizeRequest request) {
        String template = promptTemplateService.loadTemplate("summary_prompt.txt");

        String prompt = template
            + "\n\nReimbursement details:\n" + request.reimbursementDetails();

        AiCallResult summary = callModel(prompt, "Summary unavailable. Manual summary is required.");

        return new SummarizeResponse(summary.content(), summary.fallbackUsed());
    }

    public FraudCheckResponse fraudCheck(FraudCheckRequest request) {
        int topK = request.topK() == null ? 5 : request.topK();
        EmbeddingEntityType entityType;
        try {
            entityType = EmbeddingEntityType.valueOf(request.entityType().toUpperCase());
        } catch (IllegalArgumentException ex) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid entityType. Allowed: RECEIPT, REIMBURSEMENT, POLICY_DOCUMENT");
        }

        List<VectorSimilarityMatch> matches = List.of();
        List<Double> embedding = List.of();
        double maxSimilarity = 0.0;
        boolean embeddingFallbackUsed = false;

        try {
            float[] vector = embeddingModel.embed(request.contentText());
            embedding = toDoubleList(vector);
            matches = embeddingVectorJdbcRepository.findNearest(entityType, embedding, topK);

            maxSimilarity = matches.stream()
                .mapToDouble(match -> 1.0 - match.distance())
                .max()
                .orElse(0.0);
        } catch (Exception ex) {
            embeddingFallbackUsed = true;
        }

        boolean flagged = maxSimilarity >= similarityThreshold;
        String reason = embeddingFallbackUsed
            ? "Similarity model unavailable. Fallback analysis used."
            : (flagged
                ? "Similarity threshold exceeded against historical records"
                : "No high-similarity anomalies detected");

        String template = promptTemplateService.loadTemplate("fraud_detection_prompt.txt");
        String prompt = template
            + "\n\nInput text:\n" + request.contentText()
            + "\n\nSimilarity score: " + maxSimilarity
            + "\nTop matches: " + matches.stream()
                .map(match -> "[id=" + match.embeddingRecordId() + ",distance=" + match.distance() + "] " + trim(match.contentText(), 160))
                .toList();

        AiCallResult llmAssessment = callModel(prompt,
            "{\"riskScore\":0,\"flagged\":false,\"reasons\":[\"Model unavailable\"],\"recommendedAction\":\"REVIEW\"}");

        if (request.entityId() != null && !embeddingFallbackUsed && !embedding.isEmpty()) {
            embeddingVectorJdbcRepository.insert(
                entityType,
                request.entityId(),
                request.contentText(),
                "nomic-embed-text",
                embedding
            );
        }

        List<SimilarityMatchResponse> responseMatches = matches.stream()
            .map(match -> new SimilarityMatchResponse(
                match.embeddingRecordId(),
                match.entityType(),
                match.entityId(),
                match.distance(),
                trim(match.contentText(), 180)
            ))
            .toList();

        return new FraudCheckResponse(
            maxSimilarity,
            flagged,
            reason,
            llmAssessment.content(),
            llmAssessment.fallbackUsed() || embeddingFallbackUsed,
            responseMatches
        );
    }

    private AiCallResult callModel(String promptText, String fallbackContent) {
        try {
            String content = chatModel.call(new Prompt(promptText))
                .getResult()
                .getOutput()
                .getText();
            return new AiCallResult(content, false);
        } catch (Exception ex) {
            return new AiCallResult(fallbackContent, true);
        }
    }

    private List<Double> toDoubleList(float[] values) {
        List<Double> result = new ArrayList<>(values.length);
        for (float value : values) {
            result.add((double) value);
        }
        return result;
    }

    private String trim(String value, int maxLen) {
        if (value == null) {
            return "";
        }
        if (value.length() <= maxLen) {
            return value;
        }
        return value.substring(0, maxLen) + "...";
    }

    private record AiCallResult(String content, boolean fallbackUsed) {
    }
}
