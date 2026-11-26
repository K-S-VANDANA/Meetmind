package com.meetmind.meeting;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

@Service
public class MeetingDetailsService {
    private final MeetingRepository meetings;
    private final TranscriptRepository transcripts;
    private final TranscriptSegmentRepository segments;
    private final ActionItemRepository actions;
    private final ProcessingJobRepository jobs;

    public MeetingDetailsService(MeetingRepository meetings, TranscriptRepository transcripts,
                                 TranscriptSegmentRepository segments, ActionItemRepository actions,
                                 ProcessingJobRepository jobs) {
        this.meetings = meetings;
        this.transcripts = transcripts;
        this.segments = segments;
        this.actions = actions;
        this.jobs = jobs;
    }

    @Transactional(readOnly = true)
    public MeetingDetails details(Long userId, Long meetingId) {
        Meeting meeting = ownedMeeting(userId, meetingId);
        Transcript transcript = transcripts.findByMeetingId(meetingId).orElse(null);
        TranscriptDetails transcriptDetails = null;
        if (transcript != null) {
            List<SegmentDetails> transcriptSegments = segments.findAllByTranscriptIdOrderBySequenceAsc(transcript.getId())
                    .stream().map(SegmentDetails::from).toList();
            transcriptDetails = new TranscriptDetails(transcript.getFullText(), transcript.getLanguage(),
                    transcript.getProvider(), transcript.hasSpeakerLabels(), transcriptSegments);
        }
        List<ActionDetails> actionDetails = actions.findAllByMeetingIdOrderByIdAsc(meetingId)
                .stream().map(ActionDetails::from).toList();
        ProcessingJob latest = jobs.findTopByMeetingIdOrderByCreatedAtDesc(meetingId).orElse(null);
        return new MeetingDetails(meeting.getId(), meeting.getTitle(), meeting.getOriginalFilename(),
                meeting.getDurationSeconds(), meeting.getStatus().name(), meeting.isDemo(), meeting.getCreatedAt(),
                meeting.getExecutiveSummary(), meeting.getDetailedSummary(), safeList(meeting.getKeyPoints()),
                safeList(meeting.getDecisions()), safeList(meeting.getTakeaways()), meeting.getFollowupEmail(),
                transcriptDetails, actionDetails, latest == null ? null : JobDetails.from(latest));
    }

    @Transactional
    public Meeting rename(Long userId, Long meetingId, String title) {
        Meeting meeting = ownedMeeting(userId, meetingId);
        meeting.rename(title.trim());
        return meetings.save(meeting);
    }

    @Transactional
    public Meeting updateFollowupEmail(Long userId, Long meetingId, String email) {
        Meeting meeting = ownedMeeting(userId, meetingId);
        meeting.updateFollowupEmail(email);
        return meetings.save(meeting);
    }

    @Transactional
    public ActionItem updateAction(Long userId, Long meetingId, Long actionId, ActionUpdate update) {
        ownedMeeting(userId, meetingId);
        ActionItem action = actions.findByIdAndMeetingId(actionId, meetingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Action item not found"));
        ActionItem.Priority priority;
        try { priority = ActionItem.Priority.valueOf(update.priority().toUpperCase()); }
        catch (RuntimeException error) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Priority must be LOW, MEDIUM, or HIGH"); }
        action.update(update.description().trim(), blankToNull(update.ownerLabel()), blankToNull(update.dueText()),
                update.dueDate(), priority, update.completed());
        return actions.save(action);
    }

    @Transactional
    public ActionItem addAction(Long userId, Long meetingId, ActionUpdate update) {
        ownedMeeting(userId, meetingId);
        ActionItem.Priority priority;
        try { priority = ActionItem.Priority.valueOf(update.priority().toUpperCase()); }
        catch (RuntimeException error) { throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Priority must be LOW, MEDIUM, or HIGH"); }
        ActionItem action = new ActionItem(meetingId, update.description().trim(), blankToNull(update.ownerLabel()),
                blankToNull(update.dueText()), update.dueDate(), priority, ActionItem.Confidence.MEDIUM);
        action.update(action.getDescription(), action.getOwnerLabel(), action.getDueText(), action.getDueDate(),
                priority, update.completed());
        return actions.save(action);
    }

    @Transactional
    public void deleteAction(Long userId, Long meetingId, Long actionId) {
        ownedMeeting(userId, meetingId);
        ActionItem action = actions.findByIdAndMeetingId(actionId, meetingId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Action item not found"));
        actions.delete(action);
    }

    @Transactional(readOnly = true)
    public Meeting ownedMeeting(Long userId, Long meetingId) {
        return meetings.findByIdAndUserId(meetingId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Meeting not found"));
    }

    private List<String> safeList(List<String> items) { return items == null ? List.of() : items; }
    private String blankToNull(String value) { return value == null || value.isBlank() ? null : value.trim(); }

    public record ActionUpdate(@NotBlank @Size(max = 1000) String description,
                               @Size(max = 80) String ownerLabel, @Size(max = 120) String dueText,
                               LocalDate dueDate, @NotBlank String priority, boolean completed) {}

    public record MeetingDetails(Long id, String title, String originalFilename, Integer durationSeconds,
                                 String status, boolean demo, Instant createdAt, String executiveSummary,
                                 String detailedSummary, List<String> keyPoints, List<String> decisions,
                                 List<String> takeaways, String followupEmail, TranscriptDetails transcript,
                                 List<ActionDetails> actionItems, JobDetails processingJob) {}

    public record TranscriptDetails(String fullText, String language, String provider,
                                    boolean hasSpeakerLabels, List<SegmentDetails> segments) {}

    public record SegmentDetails(Integer sequence, Long startMs, Long endMs, String speakerLabel, String text) {
        static SegmentDetails from(TranscriptSegment segment) {
            return new SegmentDetails(segment.getSequence(), segment.getStartMs(), segment.getEndMs(),
                    segment.getSpeakerLabel(), segment.getText());
        }
    }

    public record ActionDetails(Long id, String description, String ownerLabel, String dueText,
                                LocalDate dueDate, String priority, String confidence, boolean completed) {
        static ActionDetails from(ActionItem item) {
            return new ActionDetails(item.getId(), item.getDescription(), item.getOwnerLabel(), item.getDueText(),
                    item.getDueDate(), item.getPriority().name(), item.getConfidence().name(), item.isCompleted());
        }
    }

    public record JobDetails(Long id, String stage, String status, int progressPercent,
                             String errorMessage, Instant startedAt, Instant finishedAt) {
        static JobDetails from(ProcessingJob job) {
            return new JobDetails(job.getId(), job.getStage().name(), job.getStatus().name(),
                    job.getProgressPercent(), job.getErrorMessage(), job.getStartedAt(), job.getFinishedAt());
        }
    }
}
