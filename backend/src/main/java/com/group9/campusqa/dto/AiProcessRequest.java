package com.group9.campusqa.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public class AiProcessRequest {

    @JsonProperty("doc_id") // 必须加
    private Long docId;

    @JsonProperty("path")
    private String path;

    @JsonProperty("title")
    private String title;

    @JsonProperty("file_name")
    private String fileName;

    @JsonProperty("callback_url") // 必须加
    private String callbackUrl;

    @JsonProperty("source_url")
    private String sourceUrl;
    @JsonProperty("source_site")
    private String sourceSite;
    @JsonProperty("source_domain")
    private String sourceDomain;
    private String category;
    @JsonProperty("published_at")
    private String publishedAt;
    @JsonProperty("crawled_at")
    private String crawledAt;
    @JsonProperty("source_updated_at")
    private String sourceUpdatedAt;
    @JsonProperty("review_status")
    private String reviewStatus;
    @JsonProperty("validity_status")
    private String validityStatus;

    public Long getDocId() { return docId; }
    public void setDocId(Long docId) { this.docId = docId; }
    public String getPath() { return path; }
    public void setPath(String path) { this.path = path; }
    public String getTitle() { return title; }
    public void setTitle(String title) { this.title = title; }
    public String getFileName() { return fileName; }
    public void setFileName(String fileName) { this.fileName = fileName; }
    public String getCallbackUrl() { return callbackUrl; }
    public void setCallbackUrl(String callbackUrl) { this.callbackUrl = callbackUrl; }
    public String getSourceUrl() { return sourceUrl; }
    public void setSourceUrl(String sourceUrl) { this.sourceUrl = sourceUrl; }
    public String getSourceSite() { return sourceSite; }
    public void setSourceSite(String sourceSite) { this.sourceSite = sourceSite; }
    public String getSourceDomain() { return sourceDomain; }
    public void setSourceDomain(String sourceDomain) { this.sourceDomain = sourceDomain; }
    public String getCategory() { return category; }
    public void setCategory(String category) { this.category = category; }
    public String getPublishedAt() { return publishedAt; }
    public void setPublishedAt(String publishedAt) { this.publishedAt = publishedAt; }
    public String getCrawledAt() { return crawledAt; }
    public void setCrawledAt(String crawledAt) { this.crawledAt = crawledAt; }
    public String getSourceUpdatedAt() { return sourceUpdatedAt; }
    public void setSourceUpdatedAt(String sourceUpdatedAt) { this.sourceUpdatedAt = sourceUpdatedAt; }
    public String getReviewStatus() { return reviewStatus; }
    public void setReviewStatus(String reviewStatus) { this.reviewStatus = reviewStatus; }
    public String getValidityStatus() { return validityStatus; }
    public void setValidityStatus(String validityStatus) { this.validityStatus = validityStatus; }
}
