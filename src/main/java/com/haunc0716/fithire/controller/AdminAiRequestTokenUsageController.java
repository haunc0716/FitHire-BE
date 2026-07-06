package com.haunc0716.fithire.controller;

import com.haunc0716.fithire.dto.admin.response.AiRequestTokenUsageResponse;
import com.haunc0716.fithire.dto.admin.response.FeatureDailyUsageStatsResponse;
import com.haunc0716.fithire.dto.admin.response.FeatureAiUsageStatsResponse;
import com.haunc0716.fithire.dto.admin.response.UserAiUsageSummaryResponse;
import com.haunc0716.fithire.service.AdminAiRequestTokenUsageService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admin/ai-token-usages")
@RequiredArgsConstructor
@Tag(name = "API AI Token Usage Admin", description = "API dashboard de xem token usage cua cac request AI.")
public class AdminAiRequestTokenUsageController {

    private final AdminAiRequestTokenUsageService adminAiRequestTokenUsageService;

    @GetMapping
    @Operation(
            summary = "Lay tat ca record token usage AI",
            description = "Tra ve toan bo record trong bang ai_request_token_usages, sap xep moi nhat truoc."
    )
    public ResponseEntity<List<AiRequestTokenUsageResponse>> getAllTokenUsages() {
        return ResponseEntity.ok(adminAiRequestTokenUsageService.getAllTokenUsages());
    }

    @GetMapping("/user-summaries")
    @Operation(
            summary = "Tong hop token AI theo tung user",
            description = "Tra ve tong token, so request, thoi gian su dung, nhom tan suat va chinh sach uu dai goi y cho tung user."
    )
    public ResponseEntity<List<UserAiUsageSummaryResponse>> getUserUsageSummaries() {
        return ResponseEntity.ok(adminAiRequestTokenUsageService.getUserUsageSummaries());
    }

    @GetMapping("/feature-stats")
    @Operation(
            summary = "Tong hop request va token AI theo chuc nang",
            description = "Tra ve so request, token tong va token trong ngay theo tung use case AI."
    )
    public ResponseEntity<List<FeatureAiUsageStatsResponse>> getFeatureUsageStats() {
        return ResponseEntity.ok(adminAiRequestTokenUsageService.getFeatureUsageStats());
    }

    @GetMapping("/feature-daily-stats")
    @Operation(
            summary = "Tong hop luot su dung AI theo ngay",
            description = "Tra ve luot su dung CV scoring va Mock Interview theo tung ngay de theo doi muc do phat trien."
    )
    public ResponseEntity<List<FeatureDailyUsageStatsResponse>> getFeatureDailyUsageStats(
            @RequestParam(defaultValue = "30") int days
    ) {
        return ResponseEntity.ok(adminAiRequestTokenUsageService.getFeatureDailyUsageStats(days));
    }
}
