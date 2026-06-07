package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.mockinterviewfeedback.request.CreateMockInterviewFeedbackRequest;
import com.haunc0716.fithire.dto.mockinterviewfeedback.request.UpdateMockInterviewFeedbackRequest;
import com.haunc0716.fithire.dto.mockinterviewfeedback.response.MockInterviewFeedbackResponse;
import com.haunc0716.fithire.dto.mockinterviewfeedback.response.MockInterviewFeedbackSummaryResponse;
import com.haunc0716.fithire.service.MockInterviewFeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping("/api/mock-interview/feedback")
@RequiredArgsConstructor
@Tag(name = "API Mock Interview Feedback", description = "CRUD feedback cho mock interview.")
public class MockInterviewFeedbackController {

    private final MockInterviewFeedbackService feedbackService;

    @PostMapping
    @Operation(summary = "Tạo feedback")
    public ResponseEntity<MockInterviewFeedbackResponse> create(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @Valid @RequestBody CreateMockInterviewFeedbackRequest request
    ) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(feedbackService.create(principal.userId(), request));
    }

    @GetMapping
    @Operation(summary = "Danh sách feedback của user hiện tại")
    public ResponseEntity<List<MockInterviewFeedbackResponse>> getAll(
            @AuthenticationPrincipal AuthUserPrincipal principal
    ) {
        return ResponseEntity.ok(feedbackService.getAll(principal.userId()));
    }

    @GetMapping("/public")
    @Operation(summary = "Danh sách tất cả feedback")
    public ResponseEntity<List<MockInterviewFeedbackSummaryResponse>> getAllFeedback() {
        return ResponseEntity.ok(feedbackService.getAllFeedback());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết feedback")
    public ResponseEntity<MockInterviewFeedbackResponse> getById(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID id
    ) {
        return ResponseEntity.ok(feedbackService.getById(principal.userId(), id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật feedback")
    public ResponseEntity<MockInterviewFeedbackResponse> update(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateMockInterviewFeedbackRequest request
    ) {
        return ResponseEntity.ok(feedbackService.update(principal.userId(), id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa mềm feedback")
    public ResponseEntity<Void> delete(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID id
    ) {
        feedbackService.delete(principal.userId(), id);
        return ResponseEntity.noContent().build();
    }
}
