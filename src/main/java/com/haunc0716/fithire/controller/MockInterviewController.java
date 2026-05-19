package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.mockinterview.request.StartMockInterviewRequest;
import com.haunc0716.fithire.dto.mockinterview.request.SubmitMockInterviewAnswerRequest;
import com.haunc0716.fithire.dto.mockinterview.response.*;
import com.haunc0716.fithire.service.MockInterviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/mock-interview")
@RequiredArgsConstructor
@Tag(
        name = "API Mock Interview",
        description = "Manage interactive mock interview sessions (ask one question, submit answer, final report)."
)
public class MockInterviewController {

    private final MockInterviewService mockInterviewService;

    @PostMapping("/sessions")
    @Operation(
            summary = "Start interview session",
            description = "Create a new mock interview session and return the first interview question."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "201", description = "Session created successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid request payload."),
            @ApiResponse(responseCode = "401", description = "Unauthorized."),
            @ApiResponse(responseCode = "403", description = "Usage limit exceeded / feature unavailable.")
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
    @Operation(
            summary = "Submit answer",
            description = "Submit answer text (or voice transcript) for current question. API returns per-answer evaluation and either next question or final report."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Answer submitted successfully."),
            @ApiResponse(responseCode = "400", description = "Invalid session/question state or invalid answer payload."),
            @ApiResponse(responseCode = "401", description = "Unauthorized."),
            @ApiResponse(responseCode = "404", description = "Session or question not found.")
    })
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

    @PostMapping("/sessions/{sessionId}/complete")
    @Operation(
            summary = "Complete interview session",
            description = "Finish an in-progress interview session early and generate final report from collected answers."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Session completed successfully."),
            @ApiResponse(responseCode = "400", description = "Cannot complete session due to invalid state."),
            @ApiResponse(responseCode = "401", description = "Unauthorized."),
            @ApiResponse(responseCode = "404", description = "Session not found.")
    })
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

    @GetMapping("/sessions/history")
    @Operation(
            summary = "Get interview history",
            description = "Get paginated mock interview history of current user."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "History returned successfully."),
            @ApiResponse(responseCode = "401", description = "Unauthorized.")
    })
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
    @Operation(
            summary = "Get interview detail",
            description = "Get full detail of one interview session, including Q&A items and final report (if completed)."
    )
    @ApiResponses(value = {
            @ApiResponse(responseCode = "200", description = "Session detail returned successfully."),
            @ApiResponse(responseCode = "401", description = "Unauthorized."),
            @ApiResponse(responseCode = "403", description = "Not allowed to access this session."),
            @ApiResponse(responseCode = "404", description = "Session not found.")
    })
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
}
