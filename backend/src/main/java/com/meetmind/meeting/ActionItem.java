package com.meetmind.meeting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.time.LocalDate;

@Entity
@Table(name = "action_items")
public class ActionItem {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false)
    private Long meetingId;

    @Column(nullable = false, length = 1000)
    private String description;

    @Column(name = "owner_label", length = 80)
    private String ownerLabel;

    @Column(name = "due_text", length = 120)
    private String dueText;

    @Column(name = "due_date")
    private LocalDate dueDate;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "enum('LOW','MEDIUM','HIGH')")
    private Priority priority = Priority.MEDIUM;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "enum('LOW','MEDIUM','HIGH')")
    private Confidence confidence = Confidence.MEDIUM;

    @Column(nullable = false)
    private boolean completed;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt = Instant.now();

    protected ActionItem() {}

    public ActionItem(Long meetingId, String description, String ownerLabel, String dueText,
                      LocalDate dueDate, Priority priority, Confidence confidence) {
        this.meetingId = meetingId;
        this.description = description;
        this.ownerLabel = ownerLabel;
        this.dueText = dueText;
        this.dueDate = dueDate;
        this.priority = priority;
        this.confidence = confidence;
    }

    public Long getId() { return id; }
    public Long getMeetingId() { return meetingId; }
    public String getDescription() { return description; }
    public String getOwnerLabel() { return ownerLabel; }
    public String getDueText() { return dueText; }
    public LocalDate getDueDate() { return dueDate; }
    public Priority getPriority() { return priority; }
    public Confidence getConfidence() { return confidence; }
    public boolean isCompleted() { return completed; }
    public Instant getCreatedAt() { return createdAt; }

    public void update(String description, String ownerLabel, String dueText, LocalDate dueDate,
                       Priority priority, boolean completed) {
        this.description = description;
        this.ownerLabel = ownerLabel;
        this.dueText = dueText;
        this.dueDate = dueDate;
        this.priority = priority;
        this.completed = completed;
        this.updatedAt = Instant.now();
    }

    public enum Priority { LOW, MEDIUM, HIGH }
    public enum Confidence { LOW, MEDIUM, HIGH }
}
