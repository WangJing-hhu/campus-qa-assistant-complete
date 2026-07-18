package com.group9.campusqa.service;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.group9.campusqa.ai.LlmClient;
import com.group9.campusqa.ai.PromptBuilder;
import com.group9.campusqa.client.AiClient;
import com.group9.campusqa.dto.AiSearchRequest;
import com.group9.campusqa.dto.chat.AiSearchResponse;
import com.group9.campusqa.dto.chat.ChatRequest;
import com.group9.campusqa.entity.KbDocument;
import com.group9.campusqa.entity.QaConversation;
import com.group9.campusqa.entity.QaRecord;
import com.group9.campusqa.mapper.KbDocumentMapper;
import com.group9.campusqa.vo.chat.ChatResponse;
import com.group9.campusqa.vo.chat.SourceVO;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.function.BooleanSupplier;
import java.util.function.Consumer;

/** 编排检索、Prompt、LLM、会话与问答记录的完整 RAG 主链路。 */
@Service
public class RagService {

    private final AiClient aiClient;
    private final PromptBuilder promptBuilder;
    private final LlmClient llmClient;
    private final ChatHistoryService historyService;
    private final KbDocumentMapper documentMapper;
    private final ObjectMapper objectMapper;
    private final int topK;
    private final double scoreThreshold;

    public RagService(
            AiClient aiClient,
            PromptBuilder promptBuilder,
            LlmClient llmClient,
            ChatHistoryService historyService,
            KbDocumentMapper documentMapper,
            ObjectMapper objectMapper,
            @Value("${campus-qa.rag.top-k:5}") int topK,
            @Value("${campus-qa.rag.score-threshold:0.70}") double scoreThreshold) {
        this.aiClient = aiClient;
        this.promptBuilder = promptBuilder;
        this.llmClient = llmClient;
        this.historyService = historyService;
        this.documentMapper = documentMapper;
        this.objectMapper = objectMapper;
        this.topK = Math.max(1, Math.min(topK, 20));
        this.scoreThreshold = Math.max(-1.0, Math.min(scoreThreshold, 1.0));
    }

    public ChatResponse ask(Long userId, ChatRequest request) {
        PreparedChat prepared = prepare(userId, request);
        long startedAt = System.currentTimeMillis();
        try {
            String answer;
            if (!promptBuilder.hasValidSources(prepared.searchResults)) {
                answer = LlmClient.NO_DATA_ANSWER;
            } else {
                answer = llmClient.chatSync(promptBuilder.build(
                        prepared.searchResults, prepared.recentHistory, prepared.question));
            }
            finish(prepared, answer, "COMPLETED", null, startedAt);
            return toResponse(prepared, answer);
        } catch (RuntimeException e) {
            finish(prepared, null, "FAILED", safeMessage(e), startedAt);
            throw e;
        }
    }

    public PreparedChat prepare(Long userId, ChatRequest request) {
        String question = request.getQuestion().trim();
        boolean newConversation = request.getConversationId() == null;
        QaConversation conversation;
        if (newConversation) {
            conversation = historyService.createConversation(userId);
        } else {
            historyService.getConversationDetail(userId, request.getConversationId());
            conversation = historyService.getById(request.getConversationId());
        }

        List<QaRecord> recentHistory = historyService.getRecentHistory(
                userId, conversation.getId(), 3);
        QaRecord record = new QaRecord();
        record.setConversationId(conversation.getId());
        record.setUserId(userId);
        record.setQuestion(question);
        record.setAnswer("");
        record.setSourceDocs("[]");
        record.setStatus("PENDING");
        record.setModel(llmClient.getModel());
        record.setTopK(topK);
        record.setScoreThreshold(scoreThreshold);
        record.setDeleted(0);
        historyService.saveRecord(record);
        historyService.touchConversation(conversation, question, newConversation);

        try {
            List<AiSearchResponse.SearchResult> results = retrieve(question);
            List<SourceVO> sources = toSources(results);
            record.setSourceDocs(serializeSources(sources));
            historyService.updateRecord(record);
            return new PreparedChat(conversation, record, question, results, sources, recentHistory);
        } catch (RuntimeException error) {
            record.setStatus("FAILED");
            record.setErrorMessage(safeMessage(error));
            historyService.updateRecord(record);
            throw error;
        }
    }

    public LlmClient.StreamResult stream(
            PreparedChat prepared,
            Consumer<String> onToken,
            BooleanSupplier interrupted) {
        long startedAt = System.currentTimeMillis();
        if (!promptBuilder.hasValidSources(prepared.searchResults)) {
            String answer = LlmClient.NO_DATA_ANSWER;
            onToken.accept(answer);
            finish(prepared, answer, "COMPLETED", null, startedAt);
            return new LlmClient.StreamResult(answer, false);
        }

        try {
            LlmClient.StreamResult result = llmClient.chatStream(
                    promptBuilder.build(prepared.searchResults, prepared.recentHistory, prepared.question),
                    onToken,
                    interrupted);
            finish(prepared, result.getText(),
                    result.isInterrupted() ? "INTERRUPTED" : "COMPLETED",
                    null, startedAt);
            return result;
        } catch (RuntimeException e) {
            finish(prepared, null, "FAILED", safeMessage(e), startedAt);
            throw e;
        }
    }

    public void markInterrupted(PreparedChat prepared, String partialAnswer, long startedAt) {
        finish(prepared, partialAnswer, "INTERRUPTED", null, startedAt);
    }

    public void markFailed(PreparedChat prepared, String partialAnswer, Throwable error, long startedAt) {
        finish(prepared, partialAnswer, "FAILED", safeMessage(error), startedAt);
    }

    private List<AiSearchResponse.SearchResult> retrieve(String question) {
        AiSearchRequest request = new AiSearchRequest();
        request.setQuestion(question);
        request.setTopK(Math.min(20, topK * 4));
        AiSearchResponse response = aiClient.searchForChat(request);
        if (response == null || response.getResults() == null) return List.of();
        List<AiSearchResponse.SearchResult> candidates = response.getResults().stream()
                .filter(result -> result.getScore() != null && result.getScore() >= scoreThreshold)
                .sorted(Comparator.comparing(AiSearchResponse.SearchResult::getScore).reversed())
                .toList();
        List<AiSearchResponse.SearchResult> valid = new ArrayList<>();
        Set<String> seenChunks = new HashSet<>();
        for (AiSearchResponse.SearchResult result : candidates) {
            if (result.getDocId() == null || result.getChunkIdx() == null) continue;
            KbDocument document = documentMapper.selectById(result.getDocId());
            if (document == null || !"COMPLETED".equals(document.getStatus())) continue;
            String key = sourceFingerprint(result);
            if (!seenChunks.add(key)) continue;
            valid.add(result);
            if (valid.size() >= topK) break;
        }
        return valid;
    }

    private String sourceFingerprint(AiSearchResponse.SearchResult result) {
        String title = result.getTitle() == null ? result.getFileName() : result.getTitle();
        String normalizedTitle = title == null ? "" : title.strip().toLowerCase(Locale.ROOT);
        String normalizedContent = result.getContent() == null
                ? "" : result.getContent().replaceAll("\\s+", " ").strip();
        return normalizedTitle + ":" + result.getPageNumber() + ":" + normalizedContent;
    }

    private List<SourceVO> toSources(List<AiSearchResponse.SearchResult> results) {
        List<SourceVO> sources = new ArrayList<>();
        for (int i = 0; i < results.size(); i++) {
            AiSearchResponse.SearchResult result = results.get(i);
            SourceVO source = new SourceVO();
            source.setIndex(i + 1);
            source.setDocId(result.getDocId());
            source.setTitle(result.getTitle());
            source.setFileName(result.getFileName());
            source.setPageNumber(result.getPageNumber());
            source.setChunkIndex(result.getChunkIdx());
            source.setScore(result.getScore());
            source.setContent(result.getContent());
            source.setSourceUrl(result.getSourceUrl());
            source.setSourceSite(result.getSourceSite());
            source.setSourceDomain(result.getSourceDomain());
            source.setCategory(result.getCategory());
            source.setPublishedAt(result.getPublishedAt());
            source.setCrawledAt(result.getCrawledAt());
            source.setSourceUpdatedAt(result.getSourceUpdatedAt());
            source.setReviewStatus(result.getReviewStatus());
            source.setValidityStatus(result.getValidityStatus());
            sources.add(source);
        }
        return sources;
    }

    private void finish(PreparedChat prepared, String answer, String status,
                        String errorMessage, long startedAt) {
        QaRecord record = prepared.record;
        if (answer != null) record.setAnswer(answer);
        record.setStatus(status);
        record.setErrorMessage(errorMessage);
        long elapsed = Math.max(0, System.currentTimeMillis() - startedAt);
        record.setLatencyMs((int) Math.min(Integer.MAX_VALUE, elapsed));
        historyService.updateRecord(record);
    }

    private String serializeSources(List<SourceVO> sources) {
        try {
            return objectMapper.writeValueAsString(sources);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("来源信息序列化失败", e);
        }
    }

    private ChatResponse toResponse(PreparedChat prepared, String answer) {
        ChatResponse response = new ChatResponse();
        response.setConversationId(prepared.conversation.getId());
        response.setRecordId(prepared.record.getId());
        response.setAnswer(answer);
        response.setSources(prepared.sources);
        return response;
    }

    private String safeMessage(Throwable error) {
        String message = error == null || error.getMessage() == null
                ? "问答处理失败" : error.getMessage();
        return message.substring(0, Math.min(message.length(), 500));
    }

    public static class PreparedChat {
        private final QaConversation conversation;
        private final QaRecord record;
        private final String question;
        private final List<AiSearchResponse.SearchResult> searchResults;
        private final List<SourceVO> sources;
        private final List<QaRecord> recentHistory;

        public PreparedChat(QaConversation conversation, QaRecord record, String question,
                            List<AiSearchResponse.SearchResult> searchResults,
                            List<SourceVO> sources, List<QaRecord> recentHistory) {
            this.conversation = conversation;
            this.record = record;
            this.question = question;
            this.searchResults = searchResults;
            this.sources = sources;
            this.recentHistory = recentHistory;
        }

        public Long getConversationId() { return conversation.getId(); }
        public Long getRecordId() { return record.getId(); }
        public String getModel() { return record.getModel(); }
        public List<SourceVO> getSources() { return sources; }
    }
}
