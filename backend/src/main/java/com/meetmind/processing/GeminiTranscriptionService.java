package com.meetmind.processing;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.TimeUnit;

@Service
public class GeminiTranscriptionService {
    private final String apiKey;
    private final String model;
    private final String ffmpegPath;
    private final int chunkSeconds;
    private final RestClient http = RestClient.builder()
            .baseUrl("https://generativelanguage.googleapis.com/v1beta/models").build();

    public GeminiTranscriptionService(
            @Value("${meetmind.gemini.api-key:}") String apiKey,
            @Value("${meetmind.gemini.model:gemini-3.5-flash}") String model,
            @Value("${meetmind.ffmpeg-path:ffmpeg}") String ffmpegPath,
            @Value("${meetmind.chunk-seconds:600}") int chunkSeconds) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.ffmpegPath = ffmpegPath;
        this.chunkSeconds = chunkSeconds;
    }

    public boolean configured() { return !apiKey.isBlank(); }

    public TranscriptionResult transcribe(Path source) {
        if (!configured()) throw new TranscriptionException("Configure GEMINI_API_KEY before processing recordings.");
        Path temp = null;
        try {
            temp = Files.createTempDirectory("meetmind-gemini-audio-");
            Path output = temp.resolve("chunk-%04d.mp3");
            Process process = new ProcessBuilder(ffmpegPath, "-nostdin", "-hide_banner", "-loglevel", "error",
                    "-y", "-i", source.toString(), "-vn", "-acodec", "libmp3lame", "-b:a", "64k",
                    "-f", "segment", "-segment_time", Integer.toString(chunkSeconds),
                    "-reset_timestamps", "1", output.toString())
                    .redirectError(ProcessBuilder.Redirect.DISCARD)
                    .redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .start();
            boolean completed = process.waitFor(30, TimeUnit.MINUTES);
            if (!completed) {
                process.destroyForcibly();
                throw new TranscriptionException("Audio preparation took too long. Try a shorter recording.");
            }
            if (process.exitValue() != 0) {
                throw new TranscriptionException("FFmpeg could not prepare this recording. Check that the file contains playable audio.");
            }
            List<Path> chunks;
            try (var files = Files.list(temp)) {
                chunks = files.filter(path -> path.getFileName().toString().endsWith(".mp3"))
                        .sorted(Comparator.comparing(Path::toString)).toList();
            }
            if (chunks.isEmpty()) throw new TranscriptionException("No audio was found in this recording.");

            StringBuilder transcript = new StringBuilder();
            for (int i = 0; i < chunks.size(); i++) {
                String text = transcribeChunk(chunks.get(i), i + 1, chunks.size());
                if (text.isBlank()) throw new TranscriptionException("Gemini returned no speech for this recording.");
                if (!transcript.isEmpty()) transcript.append("\n\n");
                transcript.append(text.trim());
            }
            return new TranscriptionResult(transcript.toString(), null, "Google Gemini " + model, List.of(), false);
        } catch (TranscriptionException error) {
            throw error;
        } catch (IOException error) {
            throw new TranscriptionException("Could not read or prepare the uploaded audio file.");
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new TranscriptionException("Audio processing was interrupted.");
        } finally {
            if (temp != null) {
                try (var files = Files.list(temp)) {
                    files.forEach(path -> { try { Files.deleteIfExists(path); } catch (IOException ignored) { } });
                } catch (IOException ignored) { }
                try { Files.deleteIfExists(temp); } catch (IOException ignored) { }
            }
        }
    }

    private String transcribeChunk(Path audio, int part, int total) throws IOException {
        String instruction = "Transcribe this meeting audio verbatim. Return only the spoken words, with sensible punctuation. "
                + "Do not summarize, infer missing words, or add commentary. This is audio chunk " + part + " of " + total + ".";
        var parts = new ArrayList<Object>();
        parts.add(java.util.Map.of("inlineData", java.util.Map.of(
                "mimeType", "audio/mpeg",
                "data", Base64.getEncoder().encodeToString(Files.readAllBytes(audio)))));
        parts.add(java.util.Map.of("text", instruction));
        var request = java.util.Map.of(
                "contents", List.of(java.util.Map.of("role", "user", "parts", parts)),
                "generationConfig", java.util.Map.of("temperature", 0));
        JsonNode response;
        for (int attempt = 1; ; attempt++) {
          try {
            response = http.post().uri("/{model}:generateContent", model)
                    .header("x-goog-api-key", apiKey)
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(request).retrieve().body(JsonNode.class);
            break;
          } catch (RestClientResponseException error) {
            if (retryable(error) && attempt < 3) {
                pauseBeforeRetry(attempt);
                continue;
            }
            int status = error.getStatusCode().value();
            if (status == 429) {
                throw new TranscriptionException("Gemini free-tier usage limit reached (HTTP 429). Wait and try again later.");
            }
            if (status == 503 || status == 504) {
                throw new TranscriptionException("Gemini is temporarily busy (HTTP " + status + "). Wait a few minutes, then select Process to retry.");
            }
            throw new TranscriptionException("Gemini transcription failed (HTTP " + status + "). Check the Gemini API key and model access.");
          }
        }
        if (response == null) throw new TranscriptionException("Gemini returned an empty transcription response.");
            StringBuilder text = new StringBuilder();
            for (JsonNode candidate : response.path("candidates")) {
                for (JsonNode item : candidate.path("content").path("parts")) {
                    String value = item.path("text").asText("").trim();
                    if (!value.isEmpty()) {
                        if (!text.isEmpty()) text.append('\n');
                        text.append(value);
                    }
                }
                if (!text.isEmpty()) break;
            }
        return text.toString();
    }

    private boolean retryable(RestClientResponseException error) {
        int status = error.getStatusCode().value();
        return status == 500 || status == 502 || status == 503 || status == 504;
    }

    private void pauseBeforeRetry(int attempt) {
        try {
            Thread.sleep(1000L * attempt);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new TranscriptionException("Audio processing was interrupted while waiting to retry Gemini.");
        }
    }

    public static class TranscriptionException extends RuntimeException {
        public TranscriptionException(String message) { super(message); }
    }
}
