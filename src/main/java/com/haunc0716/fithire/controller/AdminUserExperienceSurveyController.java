package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.dto.admin.response.AdminUserExperienceSurveyResponse;
import com.haunc0716.fithire.service.UserExperienceSurveyService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/user-experience-surveys")
@RequiredArgsConstructor
@Tag(name = "API Admin Khảo sát trải nghiệm", description = "Xem dữ liệu khảo sát trải nghiệm người dùng.")
public class AdminUserExperienceSurveyController {

    private final UserExperienceSurveyService surveyService;

    @GetMapping
    @Operation(summary = "Lay danh sach khao sat trai nghiem moi nhat")
    public ResponseEntity<List<AdminUserExperienceSurveyResponse>> getLatestSurveys() {
        return ResponseEntity.ok(surveyService.getLatestForAdmin());
    }
}
