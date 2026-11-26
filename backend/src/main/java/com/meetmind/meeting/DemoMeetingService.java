package com.meetmind.meeting;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.List;

@Service
public class DemoMeetingService {
    private final MeetingRepository meetings;
    private final TranscriptRepository transcripts;
    private final TranscriptSegmentRepository segments;
    private final ActionItemRepository actions;
    private final boolean demoMode;

    public DemoMeetingService(MeetingRepository meetings, TranscriptRepository transcripts,
                              TranscriptSegmentRepository segments, ActionItemRepository actions,
                              @Value("${meetmind.demo-mode:true}") boolean demoMode) {
        this.meetings = meetings;
        this.transcripts = transcripts;
        this.segments = segments;
        this.actions = actions;
        this.demoMode = demoMode;
    }

    @Transactional
    public Meeting createForUser(Long userId) {
        if (!demoMode) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Demo mode is disabled");
        var existing = meetings.findFirstByUserIdAndDemoTrue(userId);
        if (existing.isPresent()) return existing.get();

        Meeting meeting = new Meeting(userId, "Demo: Product launch planning", "demo-product-launch.mp3", null);
        meeting.markDemo();
        meeting.complete(780,
                "This fictional sample meeting plans a small customer pilot for a product launch. The group agreed to begin with five customers and prepare onboarding materials.",
                "The team discussed keeping the initial pilot small so support can be handled carefully. They agreed to start with five customers, prepare an onboarding checklist, and review feedback after the first week. This is sample content for exploring MeetMind and was not generated from an uploaded recording.",
                List.of("Start the pilot with five customers", "Prepare onboarding materials before launch", "Review early customer feedback after one week"),
                List.of("The pilot will begin with five customers"),
                List.of("Keep the first launch group small", "Use customer feedback to guide the next rollout"),
                "Subject: Product pilot next steps\n\nHi team,\n\nThanks for the planning discussion. We agreed to begin the pilot with five customers and prepare an onboarding checklist. We will review early feedback after the first week.\n\nBest,\nMeetMind demo");
        Meeting saved = meetings.saveAndFlush(meeting);

        String sampleText = "Speaker 1: Let's keep the first product pilot small so we can support customers well.\n\n"
                + "Speaker 2: Agreed. We can begin with five customers and gather feedback during the first week.\n\n"
                + "Speaker 1: Please prepare an onboarding checklist before launch.\n\n"
                + "Speaker 2: I'll send the checklist by Friday.\n\n"
                + "Speaker 1: Great. We'll review the feedback after the first week before expanding.";
        Transcript transcript = transcripts.saveAndFlush(new Transcript(saved.getId(), sampleText,
                "English", "MeetMind demo sample", true));
        segments.saveAll(List.of(
                new TranscriptSegment(transcript.getId(), 0, 0L, 9000L, "Speaker 1", "Let's keep the first product pilot small so we can support customers well."),
                new TranscriptSegment(transcript.getId(), 1, 10000L, 19000L, "Speaker 2", "Agreed. We can begin with five customers and gather feedback during the first week."),
                new TranscriptSegment(transcript.getId(), 2, 20000L, 27000L, "Speaker 1", "Please prepare an onboarding checklist before launch."),
                new TranscriptSegment(transcript.getId(), 3, 28000L, 35000L, "Speaker 2", "I'll send the checklist by Friday."),
                new TranscriptSegment(transcript.getId(), 4, 36000L, 45000L, "Speaker 1", "Great. We'll review the feedback after the first week before expanding.")));
        actions.save(new ActionItem(saved.getId(), "Prepare an onboarding checklist before launch.",
                "Speaker 2", "Friday", null, ActionItem.Priority.MEDIUM, ActionItem.Confidence.HIGH));
        return saved;
    }
}
