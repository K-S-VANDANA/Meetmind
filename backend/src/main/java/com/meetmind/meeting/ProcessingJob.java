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

@Entity
@Table(name = "processing_jobs")
public class ProcessingJob {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false)
    private Long meetingId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "enum('VALIDATING','AUDIO_PREP','TRANSCRIBING','ANALYZING','SAVING','DONE')")
    private Stage stage = Stage.VALIDATING;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "enum('QUEUED','RUNNING','COMPLETED','FAILED')")
    private Status status = Status.QUEUED;

    @Column(name = "progress_percent", nullable = false)
    private int progressPercent;

    @Column(name = "error_message", length = 1000)
    private String errorMessage;

    @Column(name = "started_at")
    private Instant startedAt;

    @Column(name = "finished_at")
    private Instant finishedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected ProcessingJob() {}

    public ProcessingJob(Long meetingId) { this.meetingId = meetingId; }

    public Long getId() { return id; }
    public Long getMeetingId() { return meetingId; }
    public Stage getStage() { return stage; }
    public Status getStatus() { return status; }
    public int getProgressPercent() { return progressPercent; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getStartedAt() { return startedAt; }
    public Instant getFinishedAt() { return finishedAt; }

    public void start() { status = Status.RUNNING; startedAt = Instant.now(); stage = Stage.VALIDATING; progressPercent = 5; }
    public void progress(Stage stage, int percent) { this.stage = stage; this.progressPercent = percent; }
    public void complete() { stage = Stage.DONE; status = Status.COMPLETED; progressPercent = 100; finishedAt = Instant.now(); }
    public void fail(String message) { status = Status.FAILED; errorMessage = message; finishedAt = Instant.now(); }

    public enum Stage { VALIDATING, AUDIO_PREP, TRANSCRIBING, ANALYZING, SAVING, DONE }
    public enum Status { QUEUED, RUNNING, COMPLETED, FAILED }
}
