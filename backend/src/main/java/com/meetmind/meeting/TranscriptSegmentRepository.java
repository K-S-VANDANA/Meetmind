package com.meetmind.meeting;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

public interface TranscriptSegmentRepository extends JpaRepository<TranscriptSegment, Long> {
    List<TranscriptSegment> findAllByTranscriptIdOrderBySequenceAsc(Long transcriptId);
    @Transactional
    void deleteAllByTranscriptId(Long transcriptId);
}
