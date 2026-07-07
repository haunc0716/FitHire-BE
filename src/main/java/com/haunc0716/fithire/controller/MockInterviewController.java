package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.configuration.InterviewVoiceProperties;
import com.haunc0716.fithire.dto.mockinterview.request.MockInterviewFeedbackRequest;
import com.haunc0716.fithire.dto.mockinterview.request.MockInterviewTextToSpeechRequest;
import com.haunc0716.fithire.dto.mockinterview.request.StartMockInterviewRequest;
import com.haunc0716.fithire.dto.mockinterview.request.SubmitMockInterviewAnswerRequest;
import com.haunc0716.fithire.dto.mockinterview.response.CancelMockInterviewResponse;
import com.haunc0716.fithire.dto.mockinterview.response.CompleteMockInterviewResponse;
import com.haunc0716.fithire.dto.mockinterview.response.MockInterviewFeedbackResponse;
import com.haunc0716.fithire.dto.mockinterview.response.MockInterviewHistoryItemResponse;
import com.haunc0716.fithire.dto.mockinterview.response.MockInterviewJdPreviewResponse;
import com.haunc0716.fithire.dto.mockinterview.response.MockInterviewSessionDetailResponse;
import com.haunc0716.fithire.dto.mockinterview.response.StartMockInterviewResponse;
import com.haunc0716.fithire.dto.mockinterview.response.SubmitMockInterviewAnswerResponse;
import com.haunc0716.fithire.entity.MockInterviewAnswer;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.MockInterviewAnswerRepository;
import com.haunc0716.fithire.service.JobDescriptionValidationService;
import com.haunc0716.fithire.service.MockInterviewAudioStorageService;
import com.haunc0716.fithire.service.MockInterviewService;
import com.haunc0716.fithire.service.TextToSpeechService;
import com.haunc0716.fithire.service.mockinterview.model.JobDescriptionValidationResult;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;
import java.util.ArrayList;
import java.util.List;

@RestController
@RequestMapping("/api/mock-interview")
@RequiredArgsConstructor
@Tag(
        name = "API Phong van mo phong",
        description = "Quan ly phien phong van mo phong va tinh nang text-to-speech."
)
public class MockInterviewController {

    private final MockInterviewService mockInterviewService;
    private final TextToSpeechService textToSpeechService;
    private final MockInterviewAudioStorageService mockInterviewAudioStorageService;
    private final MockInterviewAnswerRepository answerRepository;
    private final InterviewVoiceProperties interviewVoiceProperties;
    private final JobDescriptionValidationService jobDescriptionValidationService;

    @PostMapping("/jd/preview")
    @Operation(summary = "Validate JD va xem truoc cac chu de phong van")
    public ResponseEntity<MockInterviewJdPreviewResponse> previewJd(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @Valid @RequestBody StartMockInterviewRequest request
    ) {

        JobDescriptionValidationResult result =
                jobDescriptionValidationService
                        .evaluateForMockInterview(
                                principal.userId(),
                                request.getJd(),
                                request.getQuestionCount()
                        );

        return ResponseEntity.ok(
                toJdPreviewResponse(result)
        );
    }

    @PostMapping("/sessions")
    @Operation(summary = "Bat dau phien phong van mo phong")
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Tao phien thanh cong."),
            @ApiResponse(responseCode = "400", description = "Du lieu dau vao khong hop le.")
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
    @Operation(summary = "Gui cau tra loi dang van ban/transcript")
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

    @PostMapping(value = "/voice/speak", produces = MediaType.APPLICATION_OCTET_STREAM_VALUE)
    @Operation(summary = "Tao audio giong noi tu cau hoi")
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
    @Operation(summary = "Lay audio cau tra loi da luu theo answer id")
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
    @Operation(summary = "Ket thuc phien phong van")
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

    @PostMapping("/sessions/{sessionId}/feedback")
    @Operation(summary = "Gui feedback sau khi hoan thanh phong van mo phong")
    public ResponseEntity<MockInterviewFeedbackResponse> submitFeedback(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID sessionId,
            @Valid @RequestBody MockInterviewFeedbackRequest request
    ) {

        return ResponseEntity.ok(
                mockInterviewService.submitFeedback(
                        principal.userId(),
                        sessionId,
                        request
                )
        );
    }

    @PostMapping("/sessions/{sessionId}/cancel")
    @Operation(summary = "Huy phien phong van dang dien ra")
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
    @Operation(summary = "Lay lich su phong van")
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
    @Operation(summary = "Lay chi tiet mot phien phong van")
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

    private MediaType parseMediaType(String mimeType) {
        if (mimeType == null || mimeType.isBlank()) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }

        try {
            return MediaType.parseMediaType(mimeType);
        } catch (Exception ignored) {
            return MediaType.APPLICATION_OCTET_STREAM;
        }
    }

    private String inferExtension(MediaType mediaType) {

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

    private MockInterviewJdPreviewResponse toJdPreviewResponse(
            JobDescriptionValidationResult result
    ) {

        return MockInterviewJdPreviewResponse
                .builder()
                .valid(result.valid())
                .questionReadinessScore(result.questionReadinessScore())
                .detectedPosition(result.detectedPosition())
                .detectedLevel(result.detectedLevel())
                .interviewTopics(buildInterviewTopics(result))
                .detectedResponsibilities(safeList(result.detectedResponsibilities()))
                .detectedSkills(safeList(result.detectedSkills()))
                .detectedTechnologies(safeList(result.detectedTechnologies()))
                .canGenerateSpecificQuestions(result.canGenerateSpecificQuestions())
                .estimatedSpecificQuestionCount(result.estimatedSpecificQuestionCount())
                .missingFields(safeList(result.missingFields()))
                .reason(result.reason())
                .suggestedFix(result.suggestedFix())
                .build();
    }

    private List<String> buildInterviewTopics(
            JobDescriptionValidationResult result
    ) {

        List<String> topics = new ArrayList<>();
        topics.addAll(safeList(result.detectedSkills()));
        topics.addAll(safeList(result.detectedTechnologies()));
        topics.addAll(safeList(result.detectedResponsibilities()));

        return topics.stream()
                .filter(item -> item != null && !item.isBlank())
                .map(String::trim)
                .distinct()
                .limit(12)
                .toList();
    }

    private List<String> safeList(
            List<String> values
    ) {

        return values == null
                ? List.of()
                : values;
    }
}
