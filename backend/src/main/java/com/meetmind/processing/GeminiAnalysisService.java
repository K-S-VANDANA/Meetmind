package com.meetmind.processing;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class GeminiAnalysisService {
    private final String apiKey;
    private final String model;
    private final ObjectMapper mapper;
    private final RestClient http = RestClient.builder()
            .baseUrl("https://generativelanguage.googleapis.com/v1beta/interactions").build();

    public GeminiAnalysisService(
            @Value("${meetmind.gemini.api-key:}") String apiKey,
            @Value("${meetmind.gemini.model:gemini-3.8-flash}") String model,
            ObjectMapper mapper) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.mapper = mapper;
    }

    public boolean configured() { return !apiKey.isBlank(); }

    public MeetingAnalysis analyze(String title, String transcript) {
        if (!configured()) throw new AnalysisException("Configure GEMINI_API_KEY before analyzing recordings.");
        if (transcript == null || transcript.isBlank()) throw new AnalysisException("A transcript is required before analysis.");

        Map<String, Object> actionSchema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "description", Map.of("type", "string"),
                        "ownerLabel", Map.of("type", "string", "description", "Use only a speaker label explicitly present in the transcript; otherwise use an empty string."),
                        "dueText", Map.of("type", "string", "description", "Quote the deadline wording only when explicitly stated; otherwise use an empty string."),
                        "dueDate", Map.of("type", "string", "description", "Use YYYY-MM-DD only if an exact date is explicitly stated; otherwise use an empty string."),
                        "priority", Map.of("type", "string", "enum", List.of("LOW", "MEDIUM", "HIGH")),
                        "confidence", Map.of("type", "string", "enum", List.of("LOW", "MEDIUM", "HIGH"))),
                "required", List.of("description", "ownerLabel", "dueText", "dueDate", "priority", "confidence"));
        Map<String, Object> schema = Map.of(
                "type", "object",
                "properties", Map.of(
                        "executiveSummary", Map.of("type", "string"),
                        "detailedSummary", Map.of("type", "string"),
                        "keyPoints", Map.of("type", "array", "items", Map.of("type", "string")),
                        "decisions", Map.of("type", "array", "items", Map.of("type", "string")),
                        "takeaways", Map.of("type", "array", "items", Map.of("type", "string")),
                        "followupEmail", Map.of("type", "string"),
                        "actionItems", Map.of("type", "array", "items", actionSchema)),
                "required", List.of("executiveSummary", "detailedSummary", "keyPoints", "decisions", "takeaways", "followupEmail", "actionItems"));

        String prompt = "Analyze the following meeting transcript. Return only facts supported by the transcript. "
                + "Never invent quotes, decisions, people, action items, dates, or deadlines. "
                + "Do not identify a real person from their voice. For action owners, only use speaker labels explicitly present in the text; otherwise leave ownerLabel empty. "
                + "Only set dueDate when the transcript explicitly gives a calendar date in YYYY-MM-DD form; otherwise leave it empty. "
                + "Do not convert relative deadlines to dates because no meeting date context is provided. "
                + "If a detail is uncertain, omit it or state the uncertainty in the summary. "
                + "If there are no decisions or action items, return empty arrays. "
                + "Write a useful professional follow-up email without adding promises or deadlines.\n\n"
                + "Meeting title: " + title + "\n\nTranscript:\n" + transcript;

        Map<String, Object> responseFormat = Map.of("type", "text", "mime_type", "application/json", "schema", schema);
        Map<String, Object> request = new LinkedHashMap<>();
        request.put("model", model);
        request.put("input", prompt);
        request.put("response_format", responseFormat);
        request.put("store", false);
        try {
            JsonNode response = null;
            for (int attempt = 1; ; attempt++) {
                try {
                    response = http.post()
                            .header("x-goog-api-key", apiKey)
                            .header("Api-Revision", "2026-05-20")
                            .contentType(MediaType.APPLICATION_JSON)
                            .body(request).retrieve().body(JsonNode.class);
                    break;
                } catch (RestClientResponseException error) {
                    int status = error.getStatusCode().value();
                    if ((status == 500 || status == 502 || status == 503 || status == 504) && attempt < 3) {
                        pauseBeforeRetry(attempt);
                        continue;
                    }
                    if (status == 503 || status == 504) {
                        throw new AnalysisException("Gemini is temporarily busy (HTTP " + status + "). Wait a few minutes, then select Process to retry.");
                    }
                    throw new AnalysisException("Gemini analysis failed (HTTP " + status + "). Check the API key, model, and account usage.");
                }
            }
            String json = outputText(response);
            MeetingAnalysis result = mapper.readValue(json, MeetingAnalysis.class);
            validate(result);
            return result;
        } catch (JsonProcessingException error) {
            throw new AnalysisException("Gemini returned analysis that did not match the required structure.");
        }
    }

    private void pauseBeforeRetry(int attempt) {
        try {
            Thread.sleep(1000L * attempt);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new AnalysisException("Meeting analysis was interrupted while waiting to retry Gemini.");
        }
    }

    private String outputText(JsonNode response) {
        if (response == null) throw new AnalysisException("Gemini returned an empty response.");
        for (JsonNode step : response.path("steps")) {
            if (!step.path("type").asText().equals("model_output")) continue;
            for (JsonNode content : step.path("content")) {
                if (content.path("type").asText().equals("text")) {
                    String text = content.path("text").asText("").trim();
                    if (!text.isEmpty()) return text;
                }
            }
        }
        throw new AnalysisException("Gemini completed without returning meeting analysis.");
    }

    private void validate(MeetingAnalysis result) {
        if (result == null || result.executiveSummary() == null || result.executiveSummary().isBlank()
                || result.detailedSummary() == null || result.keyPoints() == null || result.decisions() == null
                || result.takeaways() == null || result.followupEmail() == null || result.actionItems() == null) {
            throw new AnalysisException("Gemini analysis was incomplete; the meeting was not marked complete.");
        }
        if (result.actionItems().size() > 100 || result.keyPoints().size() > 100
                || result.decisions().size() > 100 || result.takeaways().size() > 100) {
            throw new AnalysisException("Gemini returned too many extracted items.");
        }
        for (MeetingAnalysis.Action item : result.actionItems()) {
            if (item.description() == null || item.description().isBlank()) {
                throw new AnalysisException("Gemini returned an action item without a description.");
            }
        }
    }

    public static class AnalysisException extends RuntimeException {
        public AnalysisException(String message) { super(message); }
    }
}
