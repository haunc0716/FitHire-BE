package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.dto.admin.response.AdminMockInterviewFeedbackResponse;
import com.haunc0716.fithire.service.AdminMockInterviewFeedbackService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/mock-interview-feedbacks")
@RequiredArgsConstructor
@Tag(name = "API Admin Phản hồi phỏng vấn mô phỏng", description = "Quản lý phản hồi của người dùng sau phỏng vấn mô phỏng.")
public class AdminMockInterviewFeedbackController {

    private final AdminMockInterviewFeedbackService feedbackService;

    @GetMapping
    @Operation(summary = "Lấy danh sách phản hồi phỏng vấn mô phỏng mới nhất")
    public ResponseEntity<List<AdminMockInterviewFeedbackResponse>> getLatestFeedbacks() {
        return ResponseEntity.ok(feedbackService.getLatestFeedbacks());
    }
}
