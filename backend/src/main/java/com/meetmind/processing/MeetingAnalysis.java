package com.meetmind.processing;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import java.util.List;

@JsonIgnoreProperties(ignoreUnknown = true)
public record MeetingAnalysis(String executiveSummary, String detailedSummary,
                              List<String> keyPoints, List<String> decisions,
                              List<String> takeaways, String followupEmail,
                              List<Action> actionItems) {
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record Action(String description, String ownerLabel, String dueText, String dueDate,
                         String priority, String confidence) {}
}
