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
@Tag(name = "API AI Token Usage Admin", description = "API dashboard để xem token usage của các request AI.")
public class AdminAiRequestTokenUsageController {

    private final AdminAiRequestTokenUsageService adminAiRequestTokenUsageService;

    @GetMapping
    @Operation(
            summary = "Lấy tất cả record token usage AI",
            description = "Trả về toàn bộ record trong bảng ai_request_token_usages, sắp xếp mới nhất trước."
    )
    public ResponseEntity<List<AiRequestTokenUsageResponse>> getAllTokenUsages() {
        return ResponseEntity.ok(adminAiRequestTokenUsageService.getAllTokenUsages());
    }

    @GetMapping("/user-summaries")
    @Operation(
            summary = "Tổng hợp token AI theo từng user",
            description = "Trả về tổng token, số request, thời gian sử dụng, nhóm tần suất và chính sách ưu đãi gợi ý cho từng user."
    )
    public ResponseEntity<List<UserAiUsageSummaryResponse>> getUserUsageSummaries() {
        return ResponseEntity.ok(adminAiRequestTokenUsageService.getUserUsageSummaries());
    }

    @GetMapping("/feature-stats")
    @Operation(
            summary = "Tổng hợp request và token AI theo chức năng",
            description = "Trả về số request, token tổng và token trong ngày theo từng use case AI."
    )
    public ResponseEntity<List<FeatureAiUsageStatsResponse>> getFeatureUsageStats() {
        return ResponseEntity.ok(adminAiRequestTokenUsageService.getFeatureUsageStats());
    }

    @GetMapping("/feature-daily-stats")
    @Operation(
            summary = "Tổng hợp lượt sử dụng AI theo ngày",
            description = "Trả về lượt sử dụng CV scoring và Mock Interview theo từng ngày để theo dõi mức độ phát triển."
    )
    public ResponseEntity<List<FeatureDailyUsageStatsResponse>> getFeatureDailyUsageStats(
            @RequestParam(defaultValue = "30") int days
    ) {
        return ResponseEntity.ok(adminAiRequestTokenUsageService.getFeatureDailyUsageStats(days));
    }
}
