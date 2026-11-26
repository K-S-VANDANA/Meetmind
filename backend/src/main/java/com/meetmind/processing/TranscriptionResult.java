package com.meetmind.processing;

import java.util.List;

public record TranscriptionResult(String text, String language, String provider,
                                  List<Segment> segments, boolean speakerLabels) {
    public record Segment(long startMs, long endMs, String speakerLabel, String text) {}
}
