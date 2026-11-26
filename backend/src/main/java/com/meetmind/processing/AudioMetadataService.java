package com.meetmind.processing;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.concurrent.TimeUnit;

/** Reads basic duration metadata without making a valid recording depend on ffprobe. */
@Service
public class AudioMetadataService {
    private final String ffprobePath;

    public AudioMetadataService(@Value("${meetmind.ffprobe-path:ffprobe}") String ffprobePath) {
        this.ffprobePath = ffprobePath;
    }

    public Integer durationSeconds(Path audio) {
        Process process = null;
        try {
            process = new ProcessBuilder(ffprobePath, "-v", "error", "-show_entries", "format=duration",
                    "-of", "default=noprint_wrappers=1:nokey=1", audio.toString())
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if (!process.waitFor(20, TimeUnit.SECONDS)) {
                process.destroyForcibly();
                return null;
            }
            if (process.exitValue() != 0) return null;
            String output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8).trim();
            double seconds = Double.parseDouble(output);
            if (!Double.isFinite(seconds) || seconds < 0 || seconds > Integer.MAX_VALUE) return null;
            return (int) Math.round(seconds);
        } catch (Exception ignored) {
            if (process != null) process.destroyForcibly();
            return null;
        }
    }
}
