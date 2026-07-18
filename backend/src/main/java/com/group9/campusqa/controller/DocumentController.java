package com.group9.campusqa.controller;

import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.group9.campusqa.common.Result;
import com.group9.campusqa.common.ResultCode; // 引入统一状态码
import com.group9.campusqa.exception.BizException; // 引入统一异常
import com.group9.campusqa.entity.KbDocument;
import com.group9.campusqa.service.DocumentProcessService;
import com.group9.campusqa.service.DocumentService;
import com.group9.campusqa.vo.DocumentVO;
import com.group9.campusqa.dto.CallbackRequest; // 引入回调DTO
import com.group9.campusqa.dto.AiSearchRequest;
import com.group9.campusqa.util.FileStorageUtil;
import com.group9.campusqa.context.UserContext;

import org.springframework.beans.BeanUtils;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import jakarta.servlet.http.HttpServletResponse;

import java.util.Map;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.net.URI;
import org.springframework.util.StringUtils;

@RestController
@RequestMapping("/api/doc")
public class DocumentController {

    private final DocumentService documentService;
    private final DocumentProcessService processService;
    private final FileStorageUtil fileStorageUtil;

    @Value("${campus-qa.ai.callback-token}")
    private String expectedToken;

    public DocumentController(
            DocumentService documentService,
            DocumentProcessService processService,
            FileStorageUtil fileStorageUtil
    ){
        this.documentService = documentService;
        this.processService = processService;
        this.fileStorageUtil = fileStorageUtil;
    }

    // 🌟 修复 5：使用 BizException + FORBIDDEN
    private void checkAdminRole() {
        if (UserContext.get() == null || !"admin".equals(UserContext.get().role())) {
            throw new BizException(403, "无管理员权限"); 
        }
    }

    // 🌟 修复 4：上传接口返回完整 DocumentVO
    @PostMapping("/upload")
    public Result<DocumentVO> upload(
            @RequestParam("file") MultipartFile file,
            @RequestParam(value = "title", required = false) String title,
            @RequestParam(value = "sourceUrl", required = false) String sourceUrl,
            @RequestParam(value = "sourceSite", required = false) String sourceSite,
            @RequestParam(value = "sourceDomain", required = false) String sourceDomain,
            @RequestParam(value = "category", required = false) String category,
            @RequestParam(value = "publishedAt", required = false) String publishedAt,
            @RequestParam(value = "crawledAt", required = false) String crawledAt,
            @RequestParam(value = "sourceUpdatedAt", required = false) String sourceUpdatedAt,
            @RequestParam(value = "reviewStatus", required = false) String reviewStatus,
            @RequestParam(value = "validityStatus", required = false) String validityStatus) {
        checkAdminRole();

        FileStorageUtil.StoredFile storedFile = fileStorageUtil.save(file);

        KbDocument doc = new KbDocument();
        doc.setTitle(StringUtils.hasText(title) ? title.trim() : file.getOriginalFilename());
        doc.setOriginalName(file.getOriginalFilename());
        doc.setStoredName(storedFile.getStoredName());
        doc.setFilePath(storedFile.getAbsolutePath());
        doc.setFileSize(file.getSize());

        String fileType = file.getOriginalFilename().substring(file.getOriginalFilename().lastIndexOf(".") + 1);
        doc.setFileType(fileType);
        doc.setCreateUserId(UserContext.get().id());

        if (StringUtils.hasText(sourceUrl)) {
            URI uri;
            try {
                uri = URI.create(sourceUrl.trim());
            } catch (IllegalArgumentException e) {
                throw new BizException(400, "官网来源地址格式不正确");
            }
            if (!("http".equalsIgnoreCase(uri.getScheme()) || "https".equalsIgnoreCase(uri.getScheme()))) {
                throw new BizException(400, "官网来源地址必须使用HTTP或HTTPS");
            }
            doc.setSourceUrl(sourceUrl.trim());
            doc.setSourceDomain(StringUtils.hasText(sourceDomain) ? sourceDomain.trim() : uri.getHost());
        }
        doc.setSourceSite(trimToNull(sourceSite));
        doc.setCategory(trimToNull(category));
        doc.setPublishedAt(parseDate(publishedAt));
        doc.setCrawledAt(parseDateTime(crawledAt));
        doc.setSourceUpdatedAt(parseDateTime(sourceUpdatedAt));
        doc.setReviewStatus(trimToNull(reviewStatus));
        doc.setValidityStatus(trimToNull(validityStatus));

        doc.setStatus("PENDING");
        doc.setProcessStage("UPLOADED");

        try {
            documentService.saveDocument(doc);
            processService.processDocument(doc.getId());
        } catch (Exception e) {
            fileStorageUtil.deleteFile(storedFile.getAbsolutePath());
            throw e;
        }

        DocumentVO vo = new DocumentVO();
        BeanUtils.copyProperties(doc, vo);
        return Result.success(vo);
    }

    @GetMapping("/list")
    public Result<Page<DocumentVO>> list(
            @RequestParam(defaultValue = "1") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String fileType
    ){
        checkAdminRole();
        return Result.success(documentService.queryPage(page, size, keyword, status, fileType));
    }
    
    @GetMapping("/{id}")
    public Result<DocumentVO> detail(@PathVariable Long id){
        checkAdminRole();
        return Result.success(documentService.queryById(id));
    }

    // 🌟 修复 3：支持 multipart 文件替换和标题修改
    @PutMapping("/{id}")
    public Result<DocumentVO> update(
            @PathVariable Long id, 
            @RequestParam(value = "file", required = false) MultipartFile file,
            @RequestParam(value = "title", required = false) String title) {
        checkAdminRole();
        documentService.updateDocument(id, file, title); 
        documentService.retryProcess(id);
        processService.processDocument(id);
        return Result.success(documentService.queryById(id));
    }

    @DeleteMapping("/{id}")
    public Result<String> delete(@PathVariable Long id){
        checkAdminRole();
        documentService.deleteDocumentFull(id);
        return Result.success("success");
    }

    @GetMapping("/{id}/preview")
    public void preview(@PathVariable Long id, HttpServletResponse response) throws Exception {
        documentService.streamFileToResponse(id, response, false);
    }

    @GetMapping("/{id}/download")
    public void download(@PathVariable Long id, HttpServletResponse response) throws Exception {
        documentService.streamFileToResponse(id, response, true);
    }

    @PostMapping("/search")
    public Result<?> search(@RequestBody AiSearchRequest req){
        checkAdminRole();
        return Result.success(processService.semanticSearch(req.getQuestion(), req.getTopK()));
    }

    // 🌟 修复 6：使用 CallbackRequest
    @PostMapping("/callback")
    public Map<String,String> callback(
            @RequestHeader(value = "Authorization", required = false) String authHeader,
            @RequestBody CallbackRequest body 
    ){
        String token = authHeader != null && authHeader.startsWith("Bearer ")
                ? authHeader.substring(7) : null;
        if (token == null || !java.security.MessageDigest.isEqual(
                token.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                expectedToken.getBytes(java.nio.charset.StandardCharsets.UTF_8))) {
            throw new BizException(401, "Invalid Token");
        }
        if (body.getDocId() == null) {
            throw new BizException(400, "缺少doc_id");
        }

        // 把原来传 Map 改为直接处理 DTO 字段
        documentService.updateStatusFromCallback(body); 
        return Map.of("message", "success");
    }

    private String trimToNull(String value) {
        return StringUtils.hasText(value) ? value.trim() : null;
    }

    private LocalDate parseDate(String value) {
        if (!StringUtils.hasText(value)) return null;
        try {
            return LocalDate.parse(value.trim());
        } catch (Exception e) {
            throw new BizException(400, "publishedAt格式应为yyyy-MM-dd");
        }
    }

    private LocalDateTime parseDateTime(String value) {
        if (!StringUtils.hasText(value)) return null;
        try {
            String normalized = value.trim().replace("Z", "");
            return LocalDateTime.parse(normalized);
        } catch (Exception e) {
            throw new BizException(400, "时间格式应为ISO-8601，例如2026-07-18T10:30:00");
        }
    }
}
