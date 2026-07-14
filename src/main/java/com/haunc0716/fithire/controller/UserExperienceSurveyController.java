package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.configuration.AuthUserPrincipal;
import com.haunc0716.fithire.dto.survey.request.UserExperienceSurveyRequest;
import com.haunc0716.fithire.dto.survey.response.UserExperienceSurveyStatusResponse;
import com.haunc0716.fithire.dto.survey.response.UserExperienceSurveySubmitResponse;
import com.haunc0716.fithire.exception.UnauthorizedException;
import com.haunc0716.fithire.service.UserExperienceSurveyService;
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
@RequestMapping("/api/user-experience-surveys")
@RequiredArgsConstructor
@Tag(name = "API Khảo sát trải nghiệm người dùng", description = "Khảo sát trải nghiệm người dùng và thưởng lượt chấm CV.")
public class UserExperienceSurveyController {

    private final UserExperienceSurveyService surveyService;

    @GetMapping("/me/status")
    @Operation(summary = "Kiểm tra trạng thái khảo sát của user hiện tại")
    public ResponseEntity<UserExperienceSurveyStatusResponse> getMyStatus(
            @AuthenticationPrincipal AuthUserPrincipal principal
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(surveyService.getMyStatus(principal.userId()));
    }

    @PostMapping
    @Operation(summary = "Gửi khảo sát trải nghiệm và nhận thưởng 3 lượt chấm CV")
    public ResponseEntity<UserExperienceSurveySubmitResponse> submit(
            @AuthenticationPrincipal AuthUserPrincipal principal,
            @Valid @RequestBody UserExperienceSurveyRequest request
    ) {
        if (principal == null) {
            throw new UnauthorizedException("Unauthorized.");
        }
        return ResponseEntity.ok(surveyService.submit(principal.userId(), request));
    }
}
