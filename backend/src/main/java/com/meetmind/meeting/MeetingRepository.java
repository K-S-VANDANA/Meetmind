package com.meetmind.meeting;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface MeetingRepository extends JpaRepository<Meeting, Long> {
    List<Meeting> findAllByUserIdOrderByCreatedAtDesc(Long userId);
    Optional<Meeting> findByIdAndUserId(Long id, Long userId);
    java.util.Optional<Meeting> findFirstByUserIdAndDemoTrue(Long userId);
    boolean existsByIdAndUserId(Long id, Long userId);
    long countByUserId(Long userId);
    List<Meeting> findTop5ByUserIdOrderByCreatedAtDesc(Long userId);
    @Query("select coalesce(sum(m.durationSeconds), 0) from Meeting m where m.userId = :userId")
    Long totalDurationSeconds(@Param("userId") Long userId);
}
