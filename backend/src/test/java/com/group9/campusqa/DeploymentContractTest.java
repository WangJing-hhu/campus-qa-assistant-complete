package com.group9.campusqa;

import com.group9.campusqa.client.AiClient;
import com.group9.campusqa.dto.HealthResponse;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;
import static org.mockito.Mockito.when;

@SpringBootTest
@AutoConfigureMockMvc
class DeploymentContractTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private AiClient aiClient;

    @Test
    @DisplayName("健康检查无需登录且返回 UP")
    void healthEndpointIsPublic() throws Exception {
        HealthResponse aiHealth = new HealthResponse();
        aiHealth.setStatus("OK");
        aiHealth.setModel("test-embedding");
        aiHealth.setIndexSize(0);
        when(aiClient.health()).thenReturn(aiHealth);
        mockMvc.perform(get("/api/health"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("UP"))
                .andExpect(jsonPath("$.service").value("lanzhi-backend"));
    }

    @Test
    @DisplayName("OpenAPI 文档可生成")
    void openApiDocumentIsAvailable() throws Exception {
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").isString());
    }
}
