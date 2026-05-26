package com.haunc0716.fithire.speech.controller;

import com.haunc0716.fithire.speech.dto.SpeechApiResponse;
import com.haunc0716.fithire.speech.dto.TranscriptionResult;
import com.haunc0716.fithire.speech.service.SpeechTranscriptionOrchestrator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.util.UUID;

@RestController
@RequestMapping("/api/speech")
@RequiredArgsConstructor
@Tag(name = "Speech API", description = "Speech-to-text endpoint")
public class TranscriptionController {

    private final SpeechTranscriptionOrchestrator speechTranscriptionOrchestrator;

    @PostMapping(value = "/transcribe", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Transcribe audio file")
    public ResponseEntity<SpeechApiResponse<TranscriptionResult>> transcribe(
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) UUID sessionId,
            @RequestParam(required = false) UUID questionId,
            @RequestParam(required = false) Long audioDurationMs
    ) {
        TranscriptionResult result = speechTranscriptionOrchestrator.transcribe(
                sessionId,
                questionId,
                file,
                audioDurationMs
        );

        return ResponseEntity.ok(
                SpeechApiResponse.ok(result, "Transcription successful.")
        );
    }
}
