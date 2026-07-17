package com.group9.campusqa.service.impl;

import com.group9.campusqa.client.AiClient;
import com.group9.campusqa.dto.AiProcessRequest;
import com.group9.campusqa.dto.AiProcessResponse;
import com.group9.campusqa.dto.AiSearchRequest;
import com.group9.campusqa.dto.AiSearchResponse;
import com.group9.campusqa.entity.KbDocument;
import com.group9.campusqa.mapper.KbDocumentMapper;
import com.group9.campusqa.service.DocumentProcessService;
import com.group9.campusqa.vo.AiSearchResultVO;
import com.group9.campusqa.util.DocConversionUtil;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.nio.file.Path;
import java.util.List;

@Service
public class DocumentProcessServiceImpl implements DocumentProcessService {

    private static final Logger log = LoggerFactory.getLogger(DocumentProcessServiceImpl.class);

    private final KbDocumentMapper mapper;
    private final AiClient aiClient;
    private final DocConversionUtil docConversionUtil;

    @Value("${campus-qa.ai.callback-url:http://localhost:8081/api/doc/callback}") // 建议提取到配置
    private String callbackUrl;

    public DocumentProcessServiceImpl(KbDocumentMapper mapper, AiClient aiClient,
                                      DocConversionUtil docConversionUtil){
        this.mapper = mapper;
        this.aiClient = aiClient;
        this.docConversionUtil = docConversionUtil;
    }

    @Async("docProcessExecutor")
    @Override
    public void processDocument(Long docId){
        KbDocument doc = mapper.selectById(docId);
        if (doc == null) return;

        // 严格按照文档枚举修改状态
        doc.setStatus("PROCESSING");
        doc.setProcessStage("EXTRACTING"); // 进入提取阶段
        mapper.updateById(doc);

        Path temporaryTxt = null;

        try {
            String processPath = doc.getFilePath();
            if ("doc".equalsIgnoreCase(doc.getFileType())) {
                temporaryTxt = docConversionUtil.convertToTemporaryTxt(doc.getFilePath());
                processPath = temporaryTxt.toString();
            }

            AiProcessRequest request = buildRequest(doc, processPath);
            AiProcessResponse response = aiClient.process(request);
            if (response == null || response.getStatus() == null) {
                throw new IllegalStateException("AI服务返回空响应");
            }

            doc.setStatus(response.getStatus());
            doc.setChunkCount(response.getChunkCount());
            doc.setProcessStage("DONE");
            doc.setErrorMessage(null);
            mapper.updateById(doc);

        } catch(Exception e){
            log.error("文档处理失败, docId={}", docId, e);
            doc.setStatus("FAILED");
            String message = e.getMessage() == null ? "文档处理失败" : e.getMessage();
            doc.setErrorMessage(message.substring(0, Math.min(message.length(), 1000)));
            mapper.updateById(doc);
        } finally {
            docConversionUtil.cleanup(temporaryTxt);
        }
    }

    private AiProcessRequest buildRequest(KbDocument doc, String processPath) {
        AiProcessRequest request = new AiProcessRequest();
        request.setDocId(doc.getId());
        request.setPath(processPath);
        request.setTitle(doc.getTitle());
        request.setFileName(doc.getOriginalName());
        request.setCallbackUrl(callbackUrl);
        request.setSourceUrl(doc.getSourceUrl());
        request.setSourceSite(doc.getSourceSite());
        request.setSourceDomain(doc.getSourceDomain());
        request.setCategory(doc.getCategory());
        request.setPublishedAt(doc.getPublishedAt() == null ? null : doc.getPublishedAt().toString());
        request.setCrawledAt(doc.getCrawledAt() == null ? null : doc.getCrawledAt().toString());
        request.setSourceUpdatedAt(doc.getSourceUpdatedAt() == null ? null : doc.getSourceUpdatedAt().toString());
        request.setReviewStatus(doc.getReviewStatus());
        request.setValidityStatus(doc.getValidityStatus());
        return request;
    }

    /**
     * 新增：调用 AI 服务进行语义检索
     */
    @Override
    public List<AiSearchResultVO> semanticSearch(String question, Integer topK) {
        AiSearchRequest request = new AiSearchRequest();
        request.setQuestion(question);
        request.setTopK(topK != null ? topK : 5);
        
        AiSearchResponse response = aiClient.search(request);
        return response == null || response.getResults() == null ? List.of() : response.getResults();
    }
}
