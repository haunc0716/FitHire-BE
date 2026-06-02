package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.qa.request.CreateAnswerRequest;
import com.haunc0716.fithire.dto.qa.response.AnswerResponse;
import com.haunc0716.fithire.dto.qa.response.QuestionResponse;
import com.haunc0716.fithire.enums.QuestionStatus;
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
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/questions")
@RequiredArgsConstructor
@Tag(name = "API Quản trị Hỏi đáp", description = "Quản lý và trả lời câu hỏi của người dùng.")
public class AdminQuestionController {

    private final QaService qaService;

    @GetMapping
    @Operation(summary = "Danh sách câu hỏi", description = "Lấy tất cả câu hỏi, hỗ trợ tìm theo từ khóa.")
    public ResponseEntity<List<QuestionResponse>> getAll(
            @RequestParam(value = "keyword", required = false) String keyword
    ) {
        return ResponseEntity.ok(qaService.getAllQuestions(keyword));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Chi tiết câu hỏi")
    public ResponseEntity<QuestionResponse> getById(@PathVariable UUID id) {
        return ResponseEntity.ok(qaService.getQuestionById(id));
    }

    @PostMapping("/{id}/answers")
    @Operation(summary = "Trả lời câu hỏi", description = "Tự động chuyển trạng thái câu hỏi sang ANSWERED.")
    public ResponseEntity<AnswerResponse> answer(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @PathVariable UUID id,
            @Valid @RequestBody CreateAnswerRequest request
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(qaService.addAnswer(id, principal.userId(), request));
    }

    @PatchMapping("/{id}/status")
    @Operation(summary = "Cập nhật trạng thái", description = "Đổi trạng thái câu hỏi (vd: đóng).")
    public ResponseEntity<QuestionResponse> updateStatus(
            @PathVariable UUID id,
            @RequestParam("status") QuestionStatus status
    ) {
        return ResponseEntity.ok(qaService.updateQuestionStatus(id, status));
    }

    @DeleteMapping("/{id}")
    @Operation(summary = "Xóa câu hỏi", description = "Xóa câu hỏi cùng các câu trả lời.")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        qaService.deleteQuestionByAdmin(id);
        return ResponseEntity.noContent().build();
    }
}
