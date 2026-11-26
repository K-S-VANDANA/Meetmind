package com.meetmind.dashboard;

import com.meetmind.meeting.ActionItemRepository;
import com.meetmind.meeting.Meeting;
import com.meetmind.meeting.MeetingRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;

@Service
public class DashboardService {
    private final MeetingRepository meetings;
    private final ActionItemRepository actions;

    public DashboardService(MeetingRepository meetings, ActionItemRepository actions) {
        this.meetings = meetings;
        this.actions = actions;
    }

    @Transactional(readOnly = true)
    public DashboardSummary summary(Long userId) {
        List<Meeting> all = meetings.findAllByUserIdOrderByCreatedAtDesc(userId);
        List<Long> ids = all.stream().map(Meeting::getId).toList();
        long pending = ids.isEmpty() ? 0 : actions.countByMeetingIdInAndCompletedFalse(ids);
        long processing = all.stream().filter(meeting -> meeting.getStatus() == Meeting.Status.PROCESSING).count();
        List<RecentMeeting> recent = meetings.findTop5ByUserIdOrderByCreatedAtDesc(userId).stream()
                .map(RecentMeeting::from).toList();
        return new DashboardSummary(meetings.countByUserId(userId),
                meetings.totalDurationSeconds(userId), pending, processing, recent);
    }

    public record DashboardSummary(long totalMeetings, Long totalDurationSeconds,
                                   long pendingActionItems, long processingMeetings,
                                   List<RecentMeeting> recentMeetings) {}

    public record RecentMeeting(Long id, String title, String status, Instant createdAt,
                                Integer durationSeconds, String executiveSummary) {
        static RecentMeeting from(Meeting meeting) {
            return new RecentMeeting(meeting.getId(), meeting.getTitle(), meeting.getStatus().name(),
                    meeting.getCreatedAt(), meeting.getDurationSeconds(), meeting.getExecutiveSummary());
        }
    }
}
