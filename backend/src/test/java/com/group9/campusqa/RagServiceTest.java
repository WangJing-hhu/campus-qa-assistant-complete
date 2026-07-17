package com.group9.campusqa;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.group9.campusqa.ai.LlmClient;
import com.group9.campusqa.ai.PromptBuilder;
import com.group9.campusqa.client.AiClient;
import com.group9.campusqa.dto.chat.AiSearchResponse;
import com.group9.campusqa.dto.chat.ChatRequest;
import com.group9.campusqa.entity.QaConversation;
import com.group9.campusqa.entity.QaRecord;
import com.group9.campusqa.service.ChatHistoryService;
import com.group9.campusqa.service.RagService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doAnswer;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RagServiceTest {

    private AiClient aiClient;
    private LlmClient llmClient;
    private ChatHistoryService historyService;
    private RagService ragService;

    @BeforeEach
    void setUp() {
        aiClient = mock(AiClient.class);
        llmClient = mock(LlmClient.class);
        historyService = mock(ChatHistoryService.class);

        QaConversation conversation = new QaConversation();
        conversation.setId(11L);
        when(historyService.createConversation(7L)).thenReturn(conversation);
        when(historyService.getRecentHistory(7L, 11L, 3)).thenReturn(List.of());
        when(llmClient.getModel()).thenReturn("qwen-plus");
        doAnswer(invocation -> {
            QaRecord record = invocation.getArgument(0);
            record.setId(21L);
            return record;
        }).when(historyService).saveRecord(any(QaRecord.class));

        ragService = new RagService(
                aiClient,
                new PromptBuilder("只基于资料回答", "无资料时拒答"),
                llmClient,
                historyService,
                new ObjectMapper(),
                5,
                0.70);
    }

    @Test
    void noSourcesReturnsFixedAnswerWithoutCallingLlm() {
        AiSearchResponse searchResponse = new AiSearchResponse();
        searchResponse.setResults(List.of());
        when(aiClient.searchForChat(any())).thenReturn(searchResponse);

        ChatRequest request = new ChatRequest();
        request.setQuestion("学校在哪里？");

        var response = ragService.ask(7L, request);

        assertEquals(LlmClient.NO_DATA_ANSWER, response.getAnswer());
        assertTrue(response.getSources().isEmpty());
        verify(llmClient, never()).chatSync(any());

        ArgumentCaptor<QaRecord> recordCaptor = ArgumentCaptor.forClass(QaRecord.class);
        verify(historyService, org.mockito.Mockito.atLeastOnce()).updateRecord(recordCaptor.capture());
        QaRecord finalRecord = recordCaptor.getAllValues().get(recordCaptor.getAllValues().size() - 1);
        assertEquals("COMPLETED", finalRecord.getStatus());
        assertEquals("[]", finalRecord.getSourceDocs());
    }

    @Test
    void retrievalFailureIsPersistedAsFailed() {
        when(aiClient.searchForChat(any())).thenThrow(new IllegalStateException("检索服务不可用"));

        ChatRequest request = new ChatRequest();
        request.setQuestion("查询失败也要留下记录");

        try {
            ragService.ask(7L, request);
        } catch (IllegalStateException ignored) {
            // expected
        }

        ArgumentCaptor<QaRecord> recordCaptor = ArgumentCaptor.forClass(QaRecord.class);
        verify(historyService, org.mockito.Mockito.atLeastOnce()).updateRecord(recordCaptor.capture());
        QaRecord finalRecord = recordCaptor.getAllValues().get(recordCaptor.getAllValues().size() - 1);
        assertEquals("FAILED", finalRecord.getStatus());
        assertEquals("检索服务不可用", finalRecord.getErrorMessage());
        verify(llmClient, never()).chatSync(any());
    }
}
