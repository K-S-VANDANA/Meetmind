package com.meetmind.meeting;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

@Service
public class MeetingService {
    private static final Map<String, String> SUPPORTED_AUDIO = Map.of(
            "mp3", "audio/mpeg", "wav", "audio/wav", "m4a", "audio/mp4",
            "aac", "audio/aac", "ogg", "audio/ogg", "webm", "audio/webm", "flac", "audio/flac");

    private final MeetingRepository meetings;
    private final Path storageDirectory;
    private final long maxUploadBytes;

    public MeetingService(MeetingRepository meetings,
                          @Value("${meetmind.storage-dir:./data/uploads}") String storageDirectory,
                          @Value("${meetmind.max-upload-mb:200}") long maxUploadMb) {
        this.meetings = meetings;
        this.storageDirectory = Paths.get(storageDirectory).toAbsolutePath().normalize();
        this.maxUploadBytes = maxUploadMb * 1024L * 1024L;
    }

    @Transactional
    public Meeting upload(Long userId, MultipartFile file) {
        if (file == null || file.isEmpty()) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Choose an audio file to upload");
        }
        if (file.getSize() > maxUploadBytes) {
            throw new ResponseStatusException(HttpStatus.PAYLOAD_TOO_LARGE, "Audio file exceeds the upload limit");
        }

        String originalName = safeFilename(file.getOriginalFilename());
        String extension = extensionOf(originalName);
        if (!SUPPORTED_AUDIO.containsKey(extension)) {
            throw new ResponseStatusException(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                    "Supported audio formats: MP3, WAV, M4A, AAC, OGG, WebM, and FLAC");
        }

        Path storedFile = storageDirectory.resolve(UUID.randomUUID() + "." + extension).normalize();
        if (!storedFile.startsWith(storageDirectory)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid filename");
        }

        try {
            Files.createDirectories(storageDirectory);
            file.transferTo(storedFile);
            String title = titleFrom(originalName);
            return meetings.saveAndFlush(new Meeting(userId, title, originalName, storedFile.toString()));
        } catch (IOException | RuntimeException error) {
            try { Files.deleteIfExists(storedFile); } catch (IOException ignored) { }
            if (error instanceof ResponseStatusException responseError) throw responseError;
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not save the audio file");
        }
    }

    @Transactional(readOnly = true)
    public java.util.List<Meeting> listForUser(Long userId) {
        return meetings.findAllByUserIdOrderByCreatedAtDesc(userId);
    }

    @Transactional
    public void delete(Long userId, Long meetingId) {
        Meeting meeting = meetings.findByIdAndUserId(meetingId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Meeting not found"));
        try {
            if (meeting.getStoragePath() != null) Files.deleteIfExists(Paths.get(meeting.getStoragePath()));
        } catch (IOException error) {
            throw new ResponseStatusException(HttpStatus.INTERNAL_SERVER_ERROR, "Could not remove the audio file");
        }
        meetings.delete(meeting);
    }

    private String safeFilename(String filename) {
        String cleaned = StringUtils.hasText(filename) ? filename.replace('\\', '/') : "";
        String baseName = cleaned.substring(cleaned.lastIndexOf('/') + 1).replaceAll("[\\p{Cntrl}]", "").trim();
        if (baseName.isEmpty()) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Filename is required");
        return baseName.length() > 255 ? baseName.substring(baseName.length() - 255) : baseName;
    }

    private String extensionOf(String filename) {
        int dot = filename.lastIndexOf('.');
        return dot < 0 ? "" : filename.substring(dot + 1).toLowerCase(Locale.ROOT);
    }

    private String titleFrom(String filename) {
        int dot = filename.lastIndexOf('.');
        String title = (dot > 0 ? filename.substring(0, dot) : filename).trim();
        if (title.isEmpty()) title = "Untitled meeting";
        return title.length() > 200 ? title.substring(0, 200) : title;
    }
}
