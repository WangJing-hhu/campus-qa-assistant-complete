package com.group9.campusqa.controller;

import com.group9.campusqa.client.AiClient;
import com.group9.campusqa.dto.HealthResponse;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.Map;

/** 对 Docker 编排暴露真实依赖状态，避免数据库不可用时仍报告 UP。 */
@RestController
@RequestMapping("/api/health")
public class HealthController {

    private final JdbcTemplate jdbcTemplate;
    private final AiClient aiClient;

    public HealthController(JdbcTemplate jdbcTemplate, AiClient aiClient) {
        this.jdbcTemplate = jdbcTemplate;
        this.aiClient = aiClient;
    }

    @GetMapping(produces = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Map<String, Object>> health() {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("service", "lanzhi-backend");
        body.put("timestamp", Instant.now().toString());

        boolean databaseUp = false;
        boolean aiUp = false;
        try {
            databaseUp = Integer.valueOf(1).equals(jdbcTemplate.queryForObject("SELECT 1", Integer.class));
        } catch (Exception ignored) {
            // 依赖状态会写入响应，不向外暴露数据库异常细节。
        }
        try {
            HealthResponse ai = aiClient.health();
            aiUp = ai != null && "OK".equalsIgnoreCase(ai.getStatus());
            if (ai != null) {
                body.put("embeddingModel", ai.getModel());
                body.put("indexSize", ai.getIndexSize());
            }
        } catch (Exception ignored) {
            // 同上。
        }

        body.put("database", databaseUp ? "UP" : "DOWN");
        body.put("aiService", aiUp ? "UP" : "DOWN");
        boolean up = databaseUp && aiUp;
        body.put("status", up ? "UP" : "DOWN");
        return ResponseEntity.status(up ? HttpStatus.OK : HttpStatus.SERVICE_UNAVAILABLE).body(body);
    }
}
