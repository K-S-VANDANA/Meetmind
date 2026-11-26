package com.meetmind.processing;

import com.fasterxml.jackson.databind.JsonNode;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.io.FileSystemResource;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

@Service
public class OpenAiTranscriptionService {
    private static final long SAFE_FILE_LIMIT = 24L * 1024 * 1024;
    private final String apiKey;
    private final String model;
    private final String ffmpegPath;
    private final int chunkSeconds;
    private final RestClient http = RestClient.builder().baseUrl("https://api.openai.com/v1").build();

    public OpenAiTranscriptionService(
            @Value("${meetmind.openai.api-key:}") String apiKey,
            @Value("${meetmind.openai.model:gpt-transcribe}") String model,
            @Value("${meetmind.ffmpeg-path:ffmpeg}") String ffmpegPath,
            @Value("${meetmind.chunk-seconds:600}") int chunkSeconds) {
        this.apiKey = apiKey == null ? "" : apiKey.trim();
        this.model = model;
        this.ffmpegPath = ffmpegPath;
        this.chunkSeconds = chunkSeconds;
    }

    public boolean configured() { return !apiKey.isBlank(); }

    public TranscriptionResult transcribe(Path source) {
        if (!configured()) throw new ProcessingException("Configure OPENAI_API_KEY before processing recordings.");
        try {
            long size = Files.size(source);
            String extension = extension(source);
            if (size <= SAFE_FILE_LIMIT && !extension.equals("aac")) return transcribeParts(List.of(source), 0);
            return transcribeChunks(source);
        } catch (ProcessingException error) {
            throw error;
        } catch (IOException error) {
            throw new ProcessingException("Could not read the uploaded audio file.");
        }
    }

    private TranscriptionResult transcribeChunks(Path source) throws IOException {
        Path temp = Files.createTempDirectory("meetmind-audio-");
        try {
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
                throw new ProcessingException("Audio preparation took too long. Try a shorter recording.");
            }
            if (process.exitValue() != 0) {
                throw new ProcessingException("FFmpeg could not prepare this recording. Check that the file contains playable audio.");
            }
            List<Path> chunks;
            try (var files = Files.list(temp)) {
                chunks = files.filter(path -> path.getFileName().toString().endsWith(".mp3"))
                        .sorted(Comparator.comparing(Path::toString)).toList();
            }
            if (chunks.isEmpty()) throw new ProcessingException("No audio was found in this recording.");
            return transcribeParts(chunks, chunkSeconds);
        } catch (InterruptedException error) {
            Thread.currentThread().interrupt();
            throw new ProcessingException("Audio processing was interrupted.");
        } finally {
            try (var files = Files.list(temp)) {
                files.forEach(path -> { try { Files.deleteIfExists(path); } catch (IOException ignored) { } });
            }
            Files.deleteIfExists(temp);
        }
    }

    private TranscriptionResult transcribeParts(List<Path> parts, int partDurationSeconds) {
        StringBuilder transcript = new StringBuilder();
        List<TranscriptionResult.Segment> segments = new ArrayList<>();
        String language = null;
        boolean speakers = false;
        int index = 0;
        for (Path part : parts) {
            JsonNode response = transcribeOne(part);
            String text = response.path("text").asText("").trim();
            if (text.isEmpty()) throw new ProcessingException("The transcription provider returned no speech for this recording.");
            if (!transcript.isEmpty()) transcript.append("\n\n");
            transcript.append(text);
            if (language == null && response.hasNonNull("language")) language = response.path("language").asText();
            JsonNode returnedSegments = response.path("segments");
            if (returnedSegments.isArray()) {
                long offset = (long) index * partDurationSeconds * 1000L;
                for (JsonNode segment : returnedSegments) {
                    String content = segment.path("text").asText("").trim();
                    if (content.isEmpty()) continue;
                    long start = offset + Math.round(segment.path("start").asDouble(0) * 1000);
                    long end = offset + Math.round(segment.path("end").asDouble(0) * 1000);
                    String speaker = segment.path("speaker").asText(null);
                    if (speaker != null && !speaker.isBlank()) speakers = true;
                    segments.add(new TranscriptionResult.Segment(start, end, speaker, content));
                }
            }
            index++;
        }
        return new TranscriptionResult(transcript.toString(), language, "OpenAI " + model,
                List.copyOf(segments), speakers);
    }

    private JsonNode transcribeOne(Path audio) {
        MultiValueMap<String, Object> body = new LinkedMultiValueMap<>();
        body.add("file", new FileSystemResource(audio));
        body.add("model", model);
        if (model.equals("whisper-1")) {
            body.add("response_format", "verbose_json");
            body.add("timestamp_granularities[]", "segment");
        }
        try {
            JsonNode result = http.post().uri("/audio/transcriptions")
                    .header(HttpHeaders.AUTHORIZATION, "Bearer " + apiKey)
                    .contentType(MediaType.MULTIPART_FORM_DATA)
                    .body(body).retrieve().body(JsonNode.class);
            if (result == null) throw new ProcessingException("OpenAI returned an empty transcription response.");
            return result;
        } catch (RestClientResponseException error) {
            throw new ProcessingException("OpenAI transcription failed (HTTP " + error.getStatusCode().value()
                    + "). Check the API key, model, and account usage.");
        }
    }

    private String extension(Path path) {
        String name = path.getFileName().toString();
        int dot = name.lastIndexOf('.');
        return dot < 0 ? "" : name.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    public static class ProcessingException extends RuntimeException {
        public ProcessingException(String message) { super(message); }
    }
}
