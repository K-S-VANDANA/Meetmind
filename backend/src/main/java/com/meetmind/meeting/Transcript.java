package com.meetmind.meeting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;

@Entity
@Table(name = "transcripts")
public class Transcript {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "meeting_id", nullable = false, unique = true)
    private Long meetingId;

    @Column(name = "full_text", nullable = false, columnDefinition = "longtext")
    private String fullText;

    @Column(length = 16)
    private String language;

    @Column(nullable = false, length = 40)
    private String provider;

    @Column(name = "has_speaker_labels", nullable = false)
    private boolean hasSpeakerLabels;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt = Instant.now();

    protected Transcript() {}

    public Transcript(Long meetingId, String fullText, String language, String provider, boolean hasSpeakerLabels) {
        this.meetingId = meetingId;
        this.fullText = fullText;
        this.language = language;
        this.provider = provider;
        this.hasSpeakerLabels = hasSpeakerLabels;
    }

    public Long getId() { return id; }
    public Long getMeetingId() { return meetingId; }
    public String getFullText() { return fullText; }
    public String getLanguage() { return language; }
    public String getProvider() { return provider; }
    public boolean hasSpeakerLabels() { return hasSpeakerLabels; }

    public void replace(String fullText, String language, String provider, boolean hasSpeakerLabels) {
        this.fullText = fullText;
        this.language = language;
        this.provider = provider;
        this.hasSpeakerLabels = hasSpeakerLabels;
    }
}
