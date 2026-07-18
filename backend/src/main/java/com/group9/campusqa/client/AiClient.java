package com.group9.campusqa.client;

import com.group9.campusqa.dto.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestTemplate;

@Component
public class AiClient {

    private final RestTemplate restTemplate;
    private final String aiBaseUrl;
    private final String internalToken;

    public AiClient(
            @Value("${campus-qa.ai.base-url}") String aiBaseUrl,
            @Value("${campus-qa.ai.callback-token}") String internalToken,
            @Value("${campus-qa.ai.connect-timeout:5}") int connectTimeoutSeconds,
            @Value("${campus-qa.ai.response-timeout:120}") int responseTimeoutSeconds) {
        this.aiBaseUrl = aiBaseUrl;
        this.internalToken = internalToken;
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Math.max(1, connectTimeoutSeconds) * 1000);
        factory.setReadTimeout(Math.max(1, responseTimeoutSeconds) * 1000);
        this.restTemplate = new RestTemplate(factory);
    }

    private HttpHeaders headers() {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        headers.set("X-Internal-Token", internalToken);
        return headers;
    }

    public AiProcessResponse process(AiProcessRequest request) {
        HttpEntity<AiProcessRequest> entity = new HttpEntity<>(request, headers());
        return restTemplate.postForObject(aiBaseUrl + "/process", entity, AiProcessResponse.class);
    }

    public AiSearchResponse search(AiSearchRequest request) {
        HttpEntity<AiSearchRequest> entity = new HttpEntity<>(request, headers());
        return restTemplate.postForObject(aiBaseUrl + "/search", entity, AiSearchResponse.class);
    }

    public com.group9.campusqa.dto.chat.AiSearchResponse searchForChat(AiSearchRequest request) {
        HttpEntity<AiSearchRequest> entity = new HttpEntity<>(request, headers());
        return restTemplate.postForObject(
                aiBaseUrl + "/search", entity,
                com.group9.campusqa.dto.chat.AiSearchResponse.class);
    }

    public DeleteResponse delete(Long docId) {
        HttpEntity<Void> entity = new HttpEntity<>(headers());
        return restTemplate.exchange(
                aiBaseUrl + "/document/" + docId,
                HttpMethod.DELETE,
                entity,
                DeleteResponse.class
        ).getBody();
    }

    public HealthResponse health() {
        return restTemplate.getForObject(aiBaseUrl + "/health", HealthResponse.class);
    }
}
