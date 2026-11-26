package com.meetmind.meeting;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Collection;
import java.util.Optional;

public interface ActionItemRepository extends JpaRepository<ActionItem, Long> {
    List<ActionItem> findAllByMeetingIdOrderByIdAsc(Long meetingId);
    Optional<ActionItem> findByIdAndMeetingId(Long id, Long meetingId);
    long countByMeetingIdAndCompletedFalse(Long meetingId);
    long countByMeetingIdInAndCompletedFalse(Collection<Long> meetingIds);
    @Transactional
    void deleteAllByMeetingId(Long meetingId);
}
