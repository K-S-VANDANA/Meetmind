package com.meetmind.meeting;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

@Entity
@Table(name = "transcript_segments")
public class TranscriptSegment {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "transcript_id", nullable = false)
    private Long transcriptId;

    @Column(name = "seq", nullable = false)
    private Integer sequence;

    @Column(name = "start_ms", nullable = false)
    private Long startMs;

    @Column(name = "end_ms", nullable = false)
    private Long endMs;

    @Column(name = "speaker_label", length = 40)
    private String speakerLabel;

    @Column(nullable = false, columnDefinition = "text")
    private String text;

    protected TranscriptSegment() {}

    public TranscriptSegment(Long transcriptId, Integer sequence, Long startMs, Long endMs,
                             String speakerLabel, String text) {
        this.transcriptId = transcriptId;
        this.sequence = sequence;
        this.startMs = startMs;
        this.endMs = endMs;
        this.speakerLabel = speakerLabel;
        this.text = text;
    }

    public Integer getSequence() { return sequence; }
    public Long getStartMs() { return startMs; }
    public Long getEndMs() { return endMs; }
    public String getSpeakerLabel() { return speakerLabel; }
    public String getText() { return text; }
}
