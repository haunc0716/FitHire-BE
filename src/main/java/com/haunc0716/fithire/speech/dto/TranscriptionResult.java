package com.haunc0716.fithire.speech.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class TranscriptionResult {

    private String transcript;

    private long durationMs;

    private String language;

    private Double confidence;
}
