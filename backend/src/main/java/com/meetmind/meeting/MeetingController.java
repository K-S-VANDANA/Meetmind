package com.meetmind.meeting;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@RestController
@RequestMapping("/api/meetings")
public class MeetingController {
    private final MeetingService meetingService;
    private final MeetingDetailsService detailsService;
    private final com.meetmind.processing.ProcessingPipeline processingPipeline;
    private final MeetingExportService exportService;

    public MeetingController(MeetingService meetingService, MeetingDetailsService detailsService,
                             com.meetmind.processing.ProcessingPipeline processingPipeline,
                             MeetingExportService exportService) {
        this.meetingService = meetingService;
        this.detailsService = detailsService;
        this.processingPipeline = processingPipeline;
        this.exportService = exportService;
    }

    @GetMapping
    public List<MeetingResponse> list(Authentication authentication) {
        return meetingService.listForUser(userId(authentication)).stream().map(MeetingResponse::from).toList();
    }

    @GetMapping("/capabilities")
    public ProcessingCapabilities processingCapabilities(Authentication authentication) {
        userId(authentication);
        return new ProcessingCapabilities(processingPipeline.processingAvailable(), processingPipeline.unavailableReason());
    }

    @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<MeetingResponse> upload(Authentication authentication,
                                                   @RequestPart("file") @NotNull MultipartFile file) {
        Meeting saved = meetingService.upload(userId(authentication), file);
        return ResponseEntity.status(HttpStatus.CREATED).body(MeetingResponse.from(saved));
    }

    @GetMapping("/{id}")
    public MeetingDetailsService.MeetingDetails details(Authentication authentication, @PathVariable Long id) {
        return detailsService.details(userId(authentication), id);
    }

    @PostMapping("/{id}/process")
    public ResponseEntity<ProcessingAccepted> process(Authentication authentication, @PathVariable Long id) {
        Long jobId = processingPipeline.queue(userId(authentication), id);
        processingPipeline.processAsync(jobId);
        return ResponseEntity.accepted().body(new ProcessingAccepted(jobId, "QUEUED"));
    }

    @PatchMapping("/{id}/title")
    public MeetingResponse rename(Authentication authentication, @PathVariable Long id,
                                  @Valid @RequestBody TitleUpdate update) {
        return MeetingResponse.from(detailsService.rename(userId(authentication), id, update.title()));
    }

    @PutMapping("/{id}/followup-email")
    public MeetingResponse updateFollowup(Authentication authentication, @PathVariable Long id,
                                          @Valid @RequestBody FollowupUpdate update) {
        return MeetingResponse.from(detailsService.updateFollowupEmail(userId(authentication), id, update.body()));
    }

    @PatchMapping("/{meetingId}/actions/{actionId}")
    public MeetingDetailsService.ActionDetails updateAction(Authentication authentication,
            @PathVariable Long meetingId, @PathVariable Long actionId,
            @Valid @RequestBody MeetingDetailsService.ActionUpdate update) {
        return MeetingDetailsService.ActionDetails.from(detailsService.updateAction(
                userId(authentication), meetingId, actionId, update));
    }

    @PostMapping("/{meetingId}/actions")
    public MeetingDetailsService.ActionDetails addAction(Authentication authentication,
            @PathVariable Long meetingId, @Valid @RequestBody MeetingDetailsService.ActionUpdate update) {
        return MeetingDetailsService.ActionDetails.from(detailsService.addAction(userId(authentication), meetingId, update));
    }

    @DeleteMapping("/{meetingId}/actions/{actionId}")
    public ResponseEntity<Void> deleteAction(Authentication authentication,
            @PathVariable Long meetingId, @PathVariable Long actionId) {
        detailsService.deleteAction(userId(authentication), meetingId, actionId);
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{id}/export.txt")
    public ResponseEntity<byte[]> exportText(Authentication authentication, @PathVariable Long id) {
        MeetingExportService.ExportFile file = exportService.exportText(userId(authentication), id);
        return exportResponse(file);
    }

    @GetMapping("/{id}/export.pdf")
    public ResponseEntity<byte[]> exportPdf(Authentication authentication, @PathVariable Long id) {
        MeetingExportService.ExportFile file = exportService.exportPdf(userId(authentication), id);
        return exportResponse(file);
    }

    private ResponseEntity<byte[]> exportResponse(MeetingExportService.ExportFile file) {
        String safeName = file.filename().replace("\"", "");
        return ResponseEntity.ok().contentType(MediaType.parseMediaType(file.contentType()))
                .header("Content-Disposition", "attachment; filename=\"" + safeName + "\"")
                .body(file.bytes());
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(Authentication authentication, @PathVariable Long id) {
        meetingService.delete(userId(authentication), id);
        return ResponseEntity.noContent().build();
    }

    private Long userId(Authentication authentication) {
        if (authentication == null || !(authentication.getPrincipal() instanceof Long id)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Sign in to manage meetings");
        }
        return id;
    }

    public record MeetingResponse(Long id, String title, String originalFilename,
                                  Integer durationSeconds, String status, boolean demo, Instant createdAt,
                                  String executiveSummary) {
        static MeetingResponse from(Meeting meeting) {
            return new MeetingResponse(meeting.getId(), meeting.getTitle(), meeting.getOriginalFilename(),
                    meeting.getDurationSeconds(), meeting.getStatus().name(), meeting.isDemo(),
                    meeting.getCreatedAt(), meeting.getExecutiveSummary());
        }
    }

    public record ProcessingAccepted(Long jobId, String status) {}
    public record ProcessingCapabilities(boolean canProcess, String message) {}
    public record TitleUpdate(@NotBlank @Size(max = 200) String title) {}
    public record FollowupUpdate(@NotBlank @Size(max = 30000) String body) {}
}
