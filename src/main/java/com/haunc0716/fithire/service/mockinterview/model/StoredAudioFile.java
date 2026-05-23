package com.haunc0716.fithire.service.mockinterview.model;

public record StoredAudioFile(
        String storageKey,
        String audioUrl,
        String mimeType,
        String originalFileName,
        Long sizeBytes
) {
}
