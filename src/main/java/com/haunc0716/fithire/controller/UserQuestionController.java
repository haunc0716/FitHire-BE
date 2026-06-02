package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.qa.request.CreateQuestionRequest;
import com.haunc0716.fithire.dto.qa.request.UpdateQuestionRequest;
import com.haunc0716.fithire.dto.qa.response.QuestionResponse;
import com.haunc0716.fithire.exception.UnauthorizedException;
import com.haunc0716.fithire.service.QaService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import lombok.RequiredArgsConstructor;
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

@RestController
@RequestMapping("/api/user/questions")
@RequiredArgsConstructor
@Tag(name = "API Hỏi đáp (User)", description = "Người dùng gửi câu hỏi, xem và quản lý câu hỏi của mình.")
public class UserQuestionController {

    private final QaService qaService;

    @PostMapping
    @Operation(summary = "Tạo câu hỏi mới", description = "Gửi câu hỏi tới admin để chờ trả lời.")
    public ResponseEntity<QuestionResponse> create(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @Valid @RequestBody CreateQuestionRequest request
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(qaService.createQuestion(principal.userId(), request));
    }

    @GetMapping
    @Operation(summary = "Danh sách câu hỏi của tôi", description = "Lấy các câu hỏi user đã gửi kèm câu trả lời (nếu có).")
    public ResponseEntity<List<QuestionResponse>> myQuestions(
            @AuthenticationPrincipal AuthUserPrincipal principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(qaService.getMyQuestions(principal.userId()));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết câu hỏi", description = "Lấy 1 câu hỏi theo id (chỉ chủ sở hữu).")
    public ResponseEntity<QuestionResponse> getMyQuestion(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID id
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(qaService.getMyQuestion(principal.userId(), id));
    }

    @PutMapping("/{id}")
    @Operation(summary = "Cập nhật câu hỏi", description = "Chỉ cập nhật được khi câu hỏi đang ở trạng thái PENDING.")
    public ResponseEntity<QuestionResponse> updateMyQuestion(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody UpdateQuestionRequest request
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(qaService.updateMyQuestion(principal.userId(), id, request));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa câu hỏi của tôi", description = "Xóa câu hỏi cùng các câu trả lời (nếu có).")
    public ResponseEntity<Void> deleteMyQuestion(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID id
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        qaService.deleteMyQuestion(principal.userId(), id);
        return ResponseEntity.noContent().build();
    }
}
