package com.haunc0716.fithire.service.mockinterview.model;

public record VoiceTranscriptionResult(
        String transcriptText,
        Double transcriptConfidence,
        String provider,
        String model
) {
}
