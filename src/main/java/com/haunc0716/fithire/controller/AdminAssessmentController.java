package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.dto.assessment.request.AdminAssessmentQuestionRequest;
import com.haunc0716.fithire.dto.assessment.response.AdminAssessmentQuestionResponse;
import com.haunc0716.fithire.entity.AssessmentQuestion;
import com.haunc0716.fithire.entity.AssessmentQuestionOption;
import com.haunc0716.fithire.exception.ApiException;
import com.haunc0716.fithire.repository.AssessmentQuestionOptionRepository;
import com.haunc0716.fithire.repository.AssessmentQuestionRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@RestController
@RequestMapping("/api/admin/assessment-questions")
@RequiredArgsConstructor
@Tag(name = "API Quản trị Câu hỏi Văn hóa", description = "Quản lý ngân hàng câu hỏi đánh giá văn hóa doanh nghiệp.")
public class AdminAssessmentController {

    private final AssessmentQuestionRepository questionRepository;
    private final AssessmentQuestionOptionRepository optionRepository;

    @GetMapping
    @Operation(summary = "Lấy danh sách tất cả câu hỏi")
    public ResponseEntity<List<AdminAssessmentQuestionResponse>> getAll() {
        List<AssessmentQuestion> questions = questionRepository.findAll();
        List<UUID> qIds = questions.stream().map(com.haunc0716.fithire.entity.BaseEntity::getId).toList();
        
        Map<UUID, List<AssessmentQuestionOption>> optionsByQ = optionRepository.findByQuestionIdIn(qIds).stream()
                .collect(Collectors.groupingBy(o -> o.getQuestion().getId()));
                
        return ResponseEntity.ok(questions.stream()
                .map(q -> AdminAssessmentQuestionResponse.from(q, optionsByQ.getOrDefault(q.getId(), List.of())))
                .toList());
    }

    @GetMapping("/{id}")
    @Operation(summary = "Lấy chi tiết câu hỏi")
    public ResponseEntity<AdminAssessmentQuestionResponse> getById(@PathVariable UUID id) {
        AssessmentQuestion q = questionRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question not found."));
        return ResponseEntity.ok(AdminAssessmentQuestionResponse.from(q, optionRepository.findByQuestionIdIn(List.of(id))));
    }

    @PostMapping
    @Transactional
    @Operation(summary = "Tạo câu hỏi mới")
    public ResponseEntity<AdminAssessmentQuestionResponse> create(@Valid @RequestBody AdminAssessmentQuestionRequest request) {
        AssessmentQuestion question = new AssessmentQuestion();
        question.setCode(request.code());
        question.setContent(request.content());
        question.setDisplayOrder(request.displayOrder());
        question.setActive(request.active());
        
        AssessmentQuestion saved = questionRepository.save(question);
        
        List<AssessmentQuestionOption> options = new ArrayList<>();
        for (AdminAssessmentQuestionRequest.OptionRequest optReq : request.options()) {
            AssessmentQuestionOption option = new AssessmentQuestionOption();
            option.setQuestion(saved);
            option.setOptionLabel(optReq.optionLabel());
            option.setContent(optReq.content());
            option.setCultureType(optReq.cultureType());
            option.setScoreValue(optReq.scoreValue());
            options.add(option);
        }
        optionRepository.saveAll(options);
        
        return ResponseEntity.ok(AdminAssessmentQuestionResponse.from(saved, options));
    }

    @PutMapping("/{id}")
    @Transactional
    @Operation(summary = "Cập nhật câu hỏi")
    public ResponseEntity<AdminAssessmentQuestionResponse> update(@PathVariable UUID id, @Valid @RequestBody AdminAssessmentQuestionRequest request) {
        AssessmentQuestion question = questionRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question not found."));
        
        question.setCode(request.code());
        question.setContent(request.content());
        question.setDisplayOrder(request.displayOrder());
        question.setActive(request.active());
        
        AssessmentQuestion saved = questionRepository.save(question);
        
        // Simple update: remove old options and add new ones
        List<AssessmentQuestionOption> oldOptions = optionRepository.findByQuestionIdIn(List.of(id));
        optionRepository.deleteAll(oldOptions);
        
        List<AssessmentQuestionOption> options = new ArrayList<>();
        for (AdminAssessmentQuestionRequest.OptionRequest optReq : request.options()) {
            AssessmentQuestionOption option = new AssessmentQuestionOption();
            option.setQuestion(saved);
            option.setOptionLabel(optReq.optionLabel());
            option.setContent(optReq.content());
            option.setCultureType(optReq.cultureType());
            option.setScoreValue(optReq.scoreValue());
            options.add(option);
        }
        optionRepository.saveAll(options);
        
        return ResponseEntity.ok(AdminAssessmentQuestionResponse.from(saved, options));
    }

    @DeleteMapping("/{id}")
    @Transactional
    @Operation(summary = "Xóa câu hỏi")
    public ResponseEntity<Void> delete(@PathVariable UUID id) {
        AssessmentQuestion question = questionRepository.findById(id)
                .orElseThrow(() -> new ApiException(HttpStatus.NOT_FOUND, "Question not found."));
        
        List<AssessmentQuestionOption> options = optionRepository.findByQuestionIdIn(List.of(id));
        optionRepository.deleteAll(options);
        questionRepository.delete(question);
        
        return ResponseEntity.noContent().build();
    }
}
