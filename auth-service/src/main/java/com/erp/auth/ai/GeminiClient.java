package com.erp.auth.ai;

import com.erp.auth.config.AiProperties;
import com.erp.common.exception.Exceptions;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

@Component
public class GeminiClient {

    private static final Logger log = LoggerFactory.getLogger(GeminiClient.class);

    private final AiProperties properties;
    private final RestClient.Builder restClientBuilder;
    private final ObjectMapper objectMapper;

    public GeminiClient(AiProperties properties, RestClient.Builder restClientBuilder, ObjectMapper objectMapper) {
        this.properties = properties;
        this.restClientBuilder = restClientBuilder;
        this.objectMapper = objectMapper;
    }

    public String generate(String systemInstruction, String userPrompt) {
        if (!properties.isConfigured()) {
            throw Exceptions.serviceUnavailable(
                    "Gemini is not configured. Set GEMINI_API_KEY (or app.ai.gemini-api-key) and restart auth-service.");
        }

        try {
            ObjectNode body = objectMapper.createObjectNode();
            ObjectNode system = body.putObject("system_instruction");
            ArrayNode systemParts = system.putArray("parts");
            systemParts.addObject().put("text", systemInstruction);

            ArrayNode contents = body.putArray("contents");
            ObjectNode content = contents.addObject();
            content.put("role", "user");
            ArrayNode parts = content.putArray("parts");
            parts.addObject().put("text", userPrompt);

            ObjectNode generationConfig = body.putObject("generationConfig");
            generationConfig.put("temperature", 0.4);
            generationConfig.put("maxOutputTokens", properties.getMaxOutputTokens());

            String url = properties.getGeminiBaseUrl()
                    + "/models/" + properties.getGeminiModel()
                    + ":generateContent?key=" + properties.getGeminiApiKey();

            String raw = restClientBuilder.build()
                    .post()
                    .uri(url)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(body)
                    .retrieve()
                    .body(String.class);

            return extractText(raw);
        } catch (com.erp.common.exception.ApiException ex) {
            throw ex;
        } catch (RestClientResponseException ex) {
            log.warn("Gemini API error status={} body={}", ex.getStatusCode().value(), ex.getResponseBodyAsString());
            throw Exceptions.badGateway("Gemini request failed: " + safeMessage(ex.getResponseBodyAsString()));
        } catch (Exception ex) {
            log.warn("Gemini call failed: {}", ex.getMessage());
            throw Exceptions.badGateway("Gemini request failed: " + ex.getMessage());
        }
    }

    private String extractText(String raw) throws Exception {
        JsonNode root = objectMapper.readTree(raw);
        JsonNode candidates = root.path("candidates");
        if (!candidates.isArray() || candidates.isEmpty()) {
            JsonNode block = root.path("promptFeedback").path("blockReason");
            if (!block.isMissingNode()) {
                throw Exceptions.badGateway("Gemini blocked the prompt: " + block.asText());
            }
            throw Exceptions.badGateway("Gemini returned no candidates");
        }
        JsonNode parts = candidates.get(0).path("content").path("parts");
        StringBuilder sb = new StringBuilder();
        if (parts.isArray()) {
            for (JsonNode part : parts) {
                if (part.has("text")) {
                    if (!sb.isEmpty()) {
                        sb.append('\n');
                    }
                    sb.append(part.get("text").asText());
                }
            }
        }
        String text = sb.toString().trim();
        if (text.isEmpty()) {
            throw Exceptions.badGateway("Gemini returned an empty answer");
        }
        return text;
    }

    private static String safeMessage(String body) {
        if (body == null || body.isBlank()) {
            return "upstream error";
        }
        return body.length() > 240 ? body.substring(0, 240) + "…" : body;
    }
}
