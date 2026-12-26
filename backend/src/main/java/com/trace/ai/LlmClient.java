package com.trace.ai;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;

@Slf4j
@Component
public class LlmClient {

    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper mapper = new ObjectMapper();

    @Value("${trace.llm.base-url:https://integrate.api.nvidia.com/v1}") private String baseUrl;
    @Value("${trace.llm.api-key:}") private String apiKey;
    @Value("${trace.llm.model:qwen/qwen4-35b-a3b}") private String model;
    @Value("${trace.llm.timeout-ms:25000}") private long timeoutMs;

    public boolean available() { return apiKey != null && !apiKey.isBlank(); }

    public String chat(String system, String user) {
        Exception last = null;
        for (int attempt = 0; attempt <= 1; attempt++) {
            try {
                Map<String, Object> body = Map.of("model", model, "temperature", 0.1, "max_tokens", 300,
                        "messages", java.util.List.of(
                                Map.of("role", "system", "content", system),
                                Map.of("role", "user", "content", user)));
                HttpRequest req = HttpRequest.newBuilder(URI.create(baseUrl + "/chat/completions"))
                        .timeout(Duration.ofMillis(timeoutMs))
                        .header("Authorization", "Bearer " + apiKey)
                        .header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(mapper.writeValueAsString(body)))
                        .build();
                HttpResponse<String> resp = http.send(req, HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() != 200) throw new IllegalStateException("HTTP " + resp.statusCode());
                JsonNode n = mapper.readTree(resp.body());
                return n.path("choices").path(0).path("message").path("content").asText("");
            } catch (Exception e) {
                last = e;
                log.warn("[trace-llm] attempt={} failed: {}", attempt + 1, e.getMessage());
                if (attempt == 0) { try { Thread.sleep(500); } catch (InterruptedException ie) { Thread.currentThread().interrupt(); break; } }
            }
        }
        throw new IllegalStateException("LLM 调用失败: " + (last == null ? "unknown" : last.getMessage()), last);
    }
}
