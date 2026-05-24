package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.configuration.InterviewVoiceProperties;
import com.haunc0716.fithire.dto.mockinterview.request.MockInterviewTextToSpeechRequest;
import com.haunc0716.fithire.dto.mockinterview.request.StartMockInterviewRequest;
import com.haunc0716.fithire.dto.mockinterview.request.SubmitMockInterviewAnswerRequest;
import com.haunc0716.fithire.dto.mockinterview.response.CancelMockInterviewResponse;
import com.haunc0716.fithire.dto.mockinterview.response.CompleteMockInterviewResponse;
import com.haunc0716.fithire.dto.mockinterview.response.MockInterviewSessionDetailResponse;
import com.haunc0716.fithire.dto.mockinterview.response.MockInterviewHistoryItemResponse;
import com.haunc0716.fithire.dto.mockinterview.response.MockInterviewVoiceTranscriptionResponse;
import com.haunc0716.fithire.dto.mockinterview.response.StartMockInterviewResponse;
import com.haunc0716.fithire.dto.mockinterview.response.SubmitMockInterviewAnswerResponse;
import com.haunc0716.fithire.entity.MockInterviewAnswer;
import com.haunc0716.fithire.enums.MockInterviewInputType;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.MockInterviewAnswerRepository;
import com.haunc0716.fithire.service.MockInterviewAudioStorageService;
import com.haunc0716.fithire.service.MockInterviewService;
import com.haunc0716.fithire.service.SpeechToTextService;
import com.haunc0716.fithire.service.TextToSpeechService;
import com.haunc0716.fithire.service.mockinterview.model.StoredAudioFile;
import com.haunc0716.fithire.service.mockinterview.model.VoiceTranscriptionResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
@RequestMapping("/api/mock-interview")
@RequiredArgsConstructor
@Tag(
        name = "API Phỏng vấn mô phỏng",
        description = "Quản lý phiên phỏng vấn mô phỏng và tính năng giọng nói (STT/TTS)."
)
public class MockInterviewController {

    private final MockInterviewService mockInterviewService;
    private final TextToSpeechService textToSpeechService;
    private final SpeechToTextService speechToTextService;
    private final MockInterviewAudioStorageService mockInterviewAudioStorageService;
    private final MockInterviewAnswerRepository answerRepository;
    private final InterviewVoiceProperties interviewVoiceProperties;

    @PostMapping("/sessions")
    @Operation(summary = "Bắt đầu phiên phỏng vấn mô phỏng")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Tạo phiên thành công."),
            @ApiResponse(responseCode = "400", description = "Dữ liệu đầu vào không hợp lệ.")
    })
    public ResponseEntity<StartMockInterviewResponse> startSession(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @Valid @RequestBody StartMockInterviewRequest request
    ) {

        return ResponseEntity
                .status(HttpStatus.CREATED)
                .body(
                        mockInterviewService.startSession(
                                principal.userId(),
                                request
                        )
                );
    }

    @PostMapping("/sessions/{sessionId}/answers")
    @Operation(summary = "Gửi câu trả lời dạng văn bản/transcript")
    public ResponseEntity<SubmitMockInterviewAnswerResponse> submitAnswer(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID sessionId,
            @Valid @RequestBody SubmitMockInterviewAnswerRequest request
    ) {

        return ResponseEntity.ok(
                mockInterviewService.submitAnswer(
                        principal.userId(),
                        sessionId,
                        request
                )
        );
    }

    @PostMapping(value = "/sessions/{sessionId}/answers/voice", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Gửi câu trả lời bằng file giọng nói (STT + đánh giá + lưu audio)")
    public ResponseEntity<SubmitMockInterviewAnswerResponse> submitVoiceAnswer(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID sessionId,
            @RequestParam UUID questionId,
            @RequestParam("file") MultipartFile file,
            @RequestParam(required = false) Long audioDurationMs
    ) {

        validateAudioFile(file);

        VoiceTranscriptionResult transcription =
                speechToTextService.transcribe(file);

        StoredAudioFile storedAudio =
                mockInterviewAudioStorageService.saveAnswerAudio(
                        principal.userId(),
                        sessionId,
                        questionId,
                        file
                );

        SubmitMockInterviewAnswerRequest request = buildVoiceSubmitRequest(
                questionId,
                audioDurationMs,
                transcription,
                storedAudio
        );

        SubmitMockInterviewAnswerResponse response = mockInterviewService.submitAnswer(
                principal.userId(),
                sessionId,
                request
        );

        return ResponseEntity.ok(response);
    }

    @PostMapping(value = "/voice/transcribe", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    @Operation(summary = "Chuyển đổi file giọng nói thành văn bản")
    public ResponseEntity<MockInterviewVoiceTranscriptionResponse> transcribeVoice(
            @RequestParam("file") MultipartFile file
    ) {

        validateAudioFile(file);

        VoiceTranscriptionResult transcription = speechToTextService.transcribe(file);

        return ResponseEntity.ok(
                MockInterviewVoiceTranscriptionResponse.builder()
                        .transcript(transcription.transcriptText())
                        .transcriptConfidence(transcription.transcriptConfidence())
                        .sttProvider(transcription.provider())
                        .sttModel(transcription.model())
                        .build()
        );
    }

    @PostMapping(value = "/voice/speak", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @Operation(summary = "Tạo audio giọng nói từ câu hỏi")
    public ResponseEntity<byte[]> speakText(
            @Valid @RequestBody MockInterviewTextToSpeechRequest request
    ) {

        byte[] audioBytes = textToSpeechService.generateSpeech(
                request.getText(),
                request.getVoice()
        );

        MediaType mediaType = resolveAudioMediaType();

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=question." + inferExtension(mediaType))
                .body(audioBytes);
    }

    @GetMapping("/answers/{answerId}/audio")
    @Operation(summary = "Lấy audio câu trả lời đã lưu theo answer id")
    public ResponseEntity<byte[]> getAnswerAudio(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID answerId
    ) {

        MockInterviewAnswer answer = answerRepository
                .findByIdAndSessionUserId(answerId, principal.userId())
                .orElseThrow(() -> new ApiException(
                        HttpStatus.NOT_FOUND,
                        "Answer audio not found."
                ));

        String storageKey = answer.getAudioStorageKey();
        if (storageKey == null || storageKey.isBlank()) {
            throw new ApiException(
                    HttpStatus.NOT_FOUND,
                    "This answer does not have audio."
            );
        }

        byte[] bytes = mockInterviewAudioStorageService.readByStorageKey(storageKey);

        MediaType mediaType = parseMediaType(answer.getAudioMimeType());

        return ResponseEntity.ok()
                .contentType(mediaType)
                .header(HttpHeaders.CONTENT_DISPOSITION, "inline; filename=answer-" + answer.getId() + "." + inferExtension(mediaType))
                .body(bytes);
    }

    @PostMapping("/sessions/{sessionId}/complete")
    @Operation(summary = "Kết thúc phiên phỏng vấn")
    public ResponseEntity<CompleteMockInterviewResponse> completeSession(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID sessionId
    ) {

        return ResponseEntity.ok(
                mockInterviewService.completeSession(
                        principal.userId(),
                        sessionId
                )
        );
    }

    @PostMapping("/sessions/{sessionId}/cancel")
    @Operation(summary = "Há»§y phiÃªn phá»ng váº¥n Ä‘ang diá»…n ra")
    public ResponseEntity<CancelMockInterviewResponse> cancelSession(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID sessionId
    ) {

        return ResponseEntity.ok(
                mockInterviewService.cancelSession(
                        principal.userId(),
                        sessionId
                )
        );
    }

    @GetMapping("/sessions/history")
    @Operation(summary = "Lấy lịch sử phỏng vấn")
    public ResponseEntity<Page<MockInterviewHistoryItemResponse>> getHistory(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            Pageable pageable
    ) {

        return ResponseEntity.ok(
                mockInterviewService.getHistory(
                        principal.userId(),
                        pageable
                )
        );
    }

    @GetMapping("/sessions/{sessionId}")
    @Operation(summary = "Lấy chi tiết một phiên phỏng vấn")
    public ResponseEntity<MockInterviewSessionDetailResponse> getDetail(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID sessionId
    ) {

        return ResponseEntity.ok(
                mockInterviewService.getDetail(
                        principal.userId(),
                        sessionId
                )
        );
    }

    private SubmitMockInterviewAnswerRequest buildVoiceSubmitRequest(
            UUID questionId,
            Long audioDurationMs,
            VoiceTranscriptionResult transcription,
            StoredAudioFile storedAudio
    ) {

        SubmitMockInterviewAnswerRequest request = new SubmitMockInterviewAnswerRequest();
        request.setQuestionId(questionId);
        request.setAnswerText(transcription.transcriptText());
        request.setInputType(MockInterviewInputType.VOICE_TRANSCRIPT);
        request.setAudioStorageKey(storedAudio.storageKey());
        request.setAudioMimeType(storedAudio.mimeType());
        request.setAudioOriginalFileName(storedAudio.originalFileName());
        request.setAudioSizeBytes(storedAudio.sizeBytes());
        request.setAudioDurationMs(audioDurationMs);
        request.setTranscriptConfidence(transcription.transcriptConfidence());
        request.setSttProvider(transcription.provider());
        request.setSttModel(transcription.model());

        Double speechRateWpm = calculateSpeechRateWpm(
                transcription.transcriptText(),
                audioDurationMs
        );
        request.setSpeechRateWpm(speechRateWpm);

        return request;
    }

    private Double calculateSpeechRateWpm(
            String transcript,
            Long audioDurationMs
    ) {

        if (transcript == null || transcript.isBlank()) {
            return null;
        }

        if (audioDurationMs == null || audioDurationMs <= 0) {
            return null;
        }

        int wordCount = transcript.trim().split("\\s+").length;
        if (wordCount <= 0) {
            return null;
        }

        double minutes = audioDurationMs / 60000.0;
        if (minutes <= 0) {
            return null;
        }

        double wpm = wordCount / minutes;
        return Math.round(wpm * 100.0) / 100.0;
    }

    private void validateAudioFile(
            MultipartFile file
    ) {

        if (file == null || file.isEmpty()) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "File audio là bắt buộc."
            );
        }

        String contentType = file.getContentType();
        if (contentType == null || !contentType.toLowerCase().startsWith("audio/")) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "Chỉ chấp nhận file audio."
            );
        }

        long maxBytes = interviewVoiceProperties.getMaxAudioUploadMb() * 1024L * 1024L;
        if (file.getSize() > maxBytes) {
            throw new ApiException(
                    HttpStatus.BAD_REQUEST,
                    "File audio quá lớn. Kích thước tối đa là " + interviewVoiceProperties.getMaxAudioUploadMb() + "MB."
            );
        }
    }

    private MediaType resolveAudioMediaType() {
        String format = interviewVoiceProperties.getSpeakFormat();
        if (format == null) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }

        String normalized = format.trim().toLowerCase();
        return switch (normalized) {
            case "mp3" -> MediaType.parseMediaType("audio/mpeg");
            case "wav" -> MediaType.parseMediaType("audio/wav");
            case "opus" -> MediaType.parseMediaType("audio/ogg");
            default -> MediaType.APPLICATION_OCTET_STREAM;
        };
    }

    private MediaType parseMediaType(
            String mimeType
    ) {
        if (mimeType == null || mimeType.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }

        try {
            return MediaType.parseMediaType(mimeType);
        } catch (Exception ignored) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    private String inferExtension(
            MediaType mediaType
    ) {

        if (mediaType == null) {
            return "bin";
        }

        String value = mediaType.toString().toLowerCase();
        return switch (value) {
            case "audio/mpeg" -> "mp3";
            case "audio/wav" -> "wav";
            case "audio/ogg" -> "ogg";
            default -> "bin";
        };
    }
}
