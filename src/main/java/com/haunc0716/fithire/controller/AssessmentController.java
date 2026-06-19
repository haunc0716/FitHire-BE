package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.assessment.request.SubmitAssessmentRequest;
import com.haunc0716.fithire.dto.assessment.response.AssessmentQuestionResponse;
import com.haunc0716.fithire.dto.assessment.response.SubmitAssessmentResponse;
import com.haunc0716.fithire.exception.UnauthorizedException;
import com.haunc0716.fithire.service.AssessmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/assessments")
@RequiredArgsConstructor
@Tag(name = "API Cultural Fit Assessment", description = "Nộp câu trả lời assessment và gắn tag cho user.")
public class AssessmentController {

    private final AssessmentService assessmentService;

    @GetMapping("/questions")
    @Operation(summary = "Lấy bộ câu hỏi assessment", description = "Trả danh sách câu hỏi đang active cùng các đáp án lựa chọn.")
    public ResponseEntity<java.util.List<AssessmentQuestionResponse>> getQuestions() {
        return ResponseEntity.ok(assessmentService.getActiveQuestions());
    }

    @GetMapping("/me/result")
    @Operation(summary = "Lấy kết quả assessment gần nhất", description = "Trả kết quả văn hóa doanh nghiệp gần nhất của user đang đăng nhập.")
    public ResponseEntity<SubmitAssessmentResponse> getLatestResult(
            @AuthenticationPrincipal AuthUserPrincipal principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }

        return ResponseEntity.ok(assessmentService.getLatestResult(principal.userId()));
    }

    @PostMapping("/submit")
    @Operation(summary = "Nộp câu trả lời assessment", description = "Chấm điểm câu trả lời và tự động gắn tag theo nhóm văn hóa nổi trội.")
    public ResponseEntity<SubmitAssessmentResponse> submit(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @Valid @RequestBody SubmitAssessmentRequest request
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }

        return ResponseEntity.ok(assessmentService.submitAnswers(principal.userId(), request));
    }
}
