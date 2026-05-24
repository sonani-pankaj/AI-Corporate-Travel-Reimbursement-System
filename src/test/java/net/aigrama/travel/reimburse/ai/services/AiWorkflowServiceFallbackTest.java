package net.aigrama.travel.reimburse.ai.services;

import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.test.util.ReflectionTestUtils;

import net.aigrama.travel.reimburse.dto.ai.ExtractRequest;
import net.aigrama.travel.reimburse.dto.ai.FraudCheckRequest;
import net.aigrama.travel.reimburse.dto.ai.SummarizeRequest;
import net.aigrama.travel.reimburse.repositories.EmbeddingVectorJdbcRepository;
import net.aigrama.travel.reimburse.repositories.PolicyDocumentRepository;
import net.aigrama.travel.reimburse.repositories.VectorSimilarityMatch;

@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AiWorkflowServiceFallbackTest {

    @Mock
    private ChatModel chatModel;

    @Mock
    private EmbeddingModel embeddingModel;

    @Mock
    private PromptTemplateService promptTemplateService;

    @Mock
    private EmbeddingVectorJdbcRepository embeddingVectorJdbcRepository;

    @Mock
    private PolicyDocumentRepository policyDocumentRepository;

    @InjectMocks
    private AiWorkflowService aiWorkflowService;

    @BeforeEach
    void setUp() {
        ReflectionTestUtils.setField(aiWorkflowService, "similarityThreshold", 0.83d);

        when(promptTemplateService.loadTemplate("receipt_extraction_prompt.txt")).thenReturn("extract prompt");
        when(promptTemplateService.loadTemplate("summary_prompt.txt")).thenReturn("summary prompt");
        when(promptTemplateService.loadTemplate("fraud_detection_prompt.txt")).thenReturn("fraud prompt");
    }

    @Test
    void extractShouldUseFallbackWhenChatModelFails() {
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("model unavailable"));

        var response = aiWorkflowService.extract(new ExtractRequest(1L, "merchant x total 99"));

        assertTrue(response.fallbackUsed());
        assertTrue(response.extractedJson().contains("vendor"));
    }

    @Test
    void summarizeShouldUseFallbackWhenChatModelFails() {
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("model unavailable"));

        var response = aiWorkflowService.summarize(new SummarizeRequest(1L, "trip details"));

        assertTrue(response.fallbackUsed());
        assertTrue(response.summary().contains("Summary unavailable"));
    }

    @Test
    void fraudCheckShouldUseFallbackButStillReturnSimilarityData() {
        when(chatModel.call(any(Prompt.class))).thenThrow(new RuntimeException("model unavailable"));
        when(embeddingModel.embed(any(String.class))).thenReturn(new float[] {0.1f, 0.2f, 0.3f});
        when(embeddingVectorJdbcRepository.findNearest(any(), any(), anyInt())).thenReturn(
            List.of(new VectorSimilarityMatch(5L, "REIMBURSEMENT", 7L, "near duplicate", 0.05))
        );

        var response = aiWorkflowService.fraudCheck(new FraudCheckRequest("REIMBURSEMENT", 1L, "sample text", 5));

        assertTrue(response.fallbackUsed());
        assertTrue(response.maxSimilarity() > 0.9);
        assertTrue(response.flagged());
        verify(embeddingVectorJdbcRepository).insert(any(), anyLong(), any(String.class), any(String.class), any());
    }
}
