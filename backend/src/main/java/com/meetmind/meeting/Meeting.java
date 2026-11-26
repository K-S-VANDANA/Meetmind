package com.meetmind.meeting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.Instant;
import java.util.List;

@Entity
@Table(name = "meetings")
public class Meeting {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "user_id", nullable = false)
    private Long userId;

    @Column(nullable = false, length = 200)
    private String title;

    @Column(name = "original_filename", length = 255)
    private String originalFilename;

    @Column(name = "storage_path", length = 500)
    private String storagePath;

    @Column(name = "duration_seconds")
    private Integer durationSeconds;

    @Column(name = "executive_summary", columnDefinition = "text")
    private String executiveSummary;

    @Column(name = "detailed_summary", columnDefinition = "mediumtext")
    private String detailedSummary;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(name = "key_points", columnDefinition = "json")
    private List<String> keyPoints;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    private List<String> decisions;

    @JdbcTypeCode(SqlTypes.JSON)
    @Column(columnDefinition = "json")
    private List<String> takeaways;

    @Column(name = "followup_email", columnDefinition = "mediumtext")
    private String followupEmail;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, columnDefinition = "enum('UPLOADED','PROCESSING','COMPLETED','FAILED')")
    private Status status = Status.UPLOADED;

    @Column(name = "is_demo", nullable = false)
    private boolean demo;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Meeting() {}

    public Meeting(Long userId, String title, String originalFilename, String storagePath) {
        this.userId = userId;
        this.title = title;
        this.originalFilename = originalFilename;
        this.storagePath = storagePath;
        this.createdAt = Instant.now();
    }

    public Long getId() { return id; }
    public Long getUserId() { return userId; }
    public String getTitle() { return title; }
    public String getOriginalFilename() { return originalFilename; }
    public String getStoragePath() { return storagePath; }
    public Integer getDurationSeconds() { return durationSeconds; }
    public String getExecutiveSummary() { return executiveSummary; }
    public String getDetailedSummary() { return detailedSummary; }
    public List<String> getKeyPoints() { return keyPoints; }
    public List<String> getDecisions() { return decisions; }
    public List<String> getTakeaways() { return takeaways; }
    public String getFollowupEmail() { return followupEmail; }
    public Status getStatus() { return status; }
    public boolean isDemo() { return demo; }
    public Instant getCreatedAt() { return createdAt; }

    public void beginProcessing() { this.status = Status.PROCESSING; }
    public void complete(Integer durationSeconds, String executiveSummary, String detailedSummary,
                         List<String> keyPoints, List<String> decisions, List<String> takeaways,
                         String followupEmail) {
        this.durationSeconds = durationSeconds;
        this.executiveSummary = executiveSummary;
        this.detailedSummary = detailedSummary;
        this.keyPoints = keyPoints;
        this.decisions = decisions;
        this.takeaways = takeaways;
        this.followupEmail = followupEmail;
        this.status = Status.COMPLETED;
    }
    public void fail() { this.status = Status.FAILED; }
    public void rename(String title) { this.title = title; }
    public void updateFollowupEmail(String followupEmail) { this.followupEmail = followupEmail; }
    public void markDemo() { this.demo = true; }

    public enum Status { UPLOADED, PROCESSING, COMPLETED, FAILED }
}
